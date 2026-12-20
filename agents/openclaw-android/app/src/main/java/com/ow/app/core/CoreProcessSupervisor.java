package com.ow.app.core;

import android.content.Context;
import android.util.Log;

import com.ow.app.runtime.RuntimeManager;
import com.ow.app.util.CoreUrl;
import com.ow.app.util.ErrorText;
import com.ow.app.util.ProcessUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.Writer;

/**
 * Supervises the native ARM64 OpenClaw Gateway for its whole life. Installs/verifies runtime,
 * launches `openclaw gateway run`, probes `/healthz` + Control UI root, publishes `serverUrl`,
 * and auto-restarts on unexpected exits with exponential backoff.
 */
public final class CoreProcessSupervisor {

    private static final String TAG = "CoreProcessSupervisor";

    private final Context appContext;
    private final RuntimeManager runtime;
    private final OpenUrlWatcher openUrlWatcher;

    private volatile Process process;
    private volatile boolean stopping = false;
    private Thread worker;

    public CoreProcessSupervisor(Context context, RuntimeManager runtime,
                                 OpenUrlWatcher openUrlWatcher) {
        this.appContext = context.getApplicationContext();
        this.runtime = runtime;
        this.openUrlWatcher = openUrlWatcher;
    }

    public void start() {
        stopping = false;
        worker = new Thread(this::runCore, "OpenClawGatewayThread");
        worker.start();
    }

    public void stop() {
        stopping = true;
        destroy(process);
        if (worker != null) {
            worker.interrupt();
        }
    }

    /** Triggers a clean supervised restart of the OpenClaw Gateway process. */
    public void restartProcess() {
        Process p = process;
        if (p != null) {
            destroy(p);
        }
    }

    private void runCore() {
        int attempt = 0;
        while (!stopping) {
            Writer log = CoreLogWriter.open(appContext.getFilesDir());
            try {
                CoreRuntimeState.lastError = null;
                CoreRuntimeState.restarting = false;
                CoreRuntimeState.launchUrl = null;
                CoreRuntimeState.sessionSetCookieRaw = null;
                CoreRuntimeState.sessionCookieHeader = null;
                CoreRuntimeState.setCachedInitialHtml(null);
                Process proc = CoreLauncher.launch(runtime, appContext.getFilesDir());
                process = proc;

                final Writer streamWriter = log;
                Thread streamer = new Thread(() -> streamLog(proc, streamWriter), "OpenClawStreamThread");
                streamer.setDaemon(true);
                streamer.start();

                if (!waitForReady(proc, log)) {
                    if (stopping) {
                        break;
                    }
                    destroy(proc);
                    attempt++;
                    if (attempt > CoreRestartPolicy.MAX_RESTARTS) {
                        CoreRuntimeState.restarting = false;
                        if (CoreRuntimeState.lastError == null) {
                            CoreRuntimeState.lastError =
                                    "OpenClaw Gateway did not become ready within " + CoreReadyProbe.READY_TIMEOUT_MS + "ms";
                        }
                        CoreRuntimeState.notifyStateChanged();
                        CoreLogWriter.writeLine(log, CoreRuntimeState.lastError);
                        break;
                    }
                    long delay = CoreRestartPolicy.delayFor(attempt);
                    CoreRuntimeState.restarting = true;
                    String prevReason = CoreRuntimeState.lastError;
                    if (prevReason == null || prevReason.isEmpty()) {
                        CoreRuntimeState.lastError = "OpenClaw startup timed out; retrying in " + (delay / 1000)
                                + "s (" + attempt + "/" + CoreRestartPolicy.MAX_RESTARTS + ")";
                    } else {
                        CoreRuntimeState.lastError = "OpenClaw restarting in " + (delay / 1000)
                                + "s (" + attempt + "/" + CoreRestartPolicy.MAX_RESTARTS + ")\n" + prevReason;
                    }
                    CoreRuntimeState.notifyStateChanged();
                    Log.w(TAG, CoreRuntimeState.lastError);
                    CoreLogWriter.writeLine(log, CoreRuntimeState.lastError);
                    CoreLogWriter.closeQuietly(log);
                    log = null;
                    sleepInterruptible(delay);
                    continue;
                }

                long readyAt = System.currentTimeMillis();
                try {
                    proc.waitFor();
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                if (stopping) {
                    break;
                }

                int code = ProcessUtils.exitCode(proc);
                if (System.currentTimeMillis() - readyAt >= CoreRestartPolicy.SUSTAINED_READY_MS) {
                    attempt = 0;
                }
                CoreRuntimeState.serverUrl = null;
                attempt++;
                String tail = getLastLinesFromLog(appContext.getFilesDir(), 15);
                if (attempt > CoreRestartPolicy.MAX_RESTARTS) {
                    CoreRuntimeState.restarting = false;
                    CoreRuntimeState.lastError = "OpenClaw Gateway exited " + CoreRestartPolicy.MAX_RESTARTS
                            + " times; giving up (last exit code " + code + ")"
                            + (tail.isEmpty() ? "" : "\n--- core.log tail ---\n" + tail);
                    CoreRuntimeState.notifyStateChanged();
                    CoreLogWriter.writeLine(log, CoreRuntimeState.lastError);
                    break;
                }
                long delay = CoreRestartPolicy.delayFor(attempt);
                CoreRuntimeState.restarting = true;
                CoreRuntimeState.lastError = "OpenClaw restarting in " + (delay / 1000) + "s (attempt "
                        + attempt + "/" + CoreRestartPolicy.MAX_RESTARTS + ", code " + code + ")";
                CoreRuntimeState.notifyStateChanged();
                Log.w(TAG, CoreRuntimeState.lastError);
                CoreLogWriter.writeLine(log, CoreRuntimeState.lastError);
                CoreLogWriter.closeQuietly(log);
                log = null;
                sleepInterruptible(delay);
            } catch (Exception e) {
                if (stopping) {
                    break;
                }
                Log.e(TAG, "OpenClaw start failed", e);
                CoreRuntimeState.lastError = ErrorText.describe(e);
                CoreRuntimeState.notifyStateChanged();
                CoreLogWriter.writeLine(log, "OpenClaw start failed: " + CoreRuntimeState.lastError);
                break;
            } finally {
                CoreLogWriter.closeQuietly(log);
            }
        }
    }

    private boolean waitForReady(Process proc, Writer log) {
        long start = System.currentTimeMillis();
        String gwToken = runtime.getGatewayToken();
        int port = CoreRuntimeState.httpsPort;
        while (System.currentTimeMillis() - start < CoreReadyProbe.READY_TIMEOUT_MS) {
            if (stopping) {
                return false;
            }
            if (!ProcessUtils.isAlive(proc)) {
                int code = ProcessUtils.exitCode(proc);
                ProcessUtils.sleep(200);
                String lastLogs = getLastLinesFromLog(appContext.getFilesDir(), 18);
                CoreRuntimeState.lastError = "OpenClaw exited before becoming ready (exit code " + code + ")"
                        + (lastLogs.isEmpty() ? "" : "\n--- core.log tail ---\n" + lastLogs);
                CoreLogWriter.writeLine(log, CoreRuntimeState.lastError);
                return false;
            }
            if (CoreReadyProbe.probeOnce(port, gwToken)) {
                CoreReadyProbe.warmDefaultWorkspace(port, gwToken, runtime.getDefaultWorkspaceDir());
                CoreRuntimeState.sessionToken = gwToken;
                CoreRuntimeState.serverUrl = CoreUrl.baseUrl(port) + "/";
                CoreRuntimeState.lastError = null;
                CoreRuntimeState.restarting = false;
                CoreRuntimeState.readyGeneration++;
                CoreRuntimeState.notifyStateChanged();
                Log.i(TAG, "OpenClaw Gateway ready: " + CoreRuntimeState.serverUrl);
                CoreLogWriter.writeLine(log, "OpenClaw Gateway ready: " + CoreRuntimeState.serverUrl);
                return true;
            }
        }
        return false;
    }

    private void streamLog(Process proc, Writer log) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(proc.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("listening on ws://") || line.contains("listening on http://")) {
                    synchronized (CoreRuntimeState.LAUNCH_URL_LOCK) {
                        CoreRuntimeState.launchUrl = "http://127.0.0.1:" + CoreRuntimeState.httpsPort + "/";
                        CoreRuntimeState.LAUNCH_URL_LOCK.notifyAll();
                    }
                }
                String safeLine = CoreLogRedactor.redact(line);
                Log.d(TAG, safeLine);
                CoreLogWriter.writeLine(log, safeLine);
                if (line.contains("android-oauth-complete")) {
                    Log.i(TAG, "OAuth completed in browser; bringing OpenClaw task to front");
                    com.ow.app.oauth.OAuthCallbackActivity.bringAppToFront(appContext);
                }
                openUrlWatcher.handleStreamLine(line);
            }
        } catch (Exception e) {
            Log.w(TAG, "log stream ended", e);
        }
    }

    private void sleepInterruptible(long ms) {
        long end = System.currentTimeMillis() + ms;
        while (!stopping) {
            long left = end - System.currentTimeMillis();
            if (left <= 0) {
                return;
            }
            ProcessUtils.sleep(Math.min(left, 250));
        }
    }

    private static void destroy(Process proc) {
        if (proc != null) {
            proc.destroy();
        }
    }

    private static String getLastLinesFromLog(File filesDir, int maxLines) {
        File logFile = new File(filesDir, "logs/core.log");
        if (!logFile.isFile()) {
            return "";
        }
        java.util.ArrayDeque<String> lines = new java.util.ArrayDeque<>(maxLines + 1);
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(logFile, "r")) {
            long len = raf.length();
            long start = Math.max(0L, len - 16384L);
            raf.seek(start);
            byte[] tail = new byte[(int) (len - start)];
            raf.readFully(tail);
            String chunk = new String(tail, java.nio.charset.StandardCharsets.UTF_8);
            int idx = start > 0 ? chunk.indexOf('\n') + 1 : 0;
            for (String line : chunk.substring(Math.max(0, idx)).split("\r?\n")) {
                String clean = line.replaceAll("\u001B\\[[0-9;?]*[ -/]*[@-~]", "");
                if (lines.size() >= maxLines) {
                    lines.pollFirst();
                }
                lines.addLast(clean);
            }
        } catch (Exception ignored) {
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String l : lines) {
            if (!first) sb.append('\n');
            first = false;
            sb.append(l);
        }
        return sb.toString();
    }
}
