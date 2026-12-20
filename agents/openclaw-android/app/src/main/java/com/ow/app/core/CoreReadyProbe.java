package com.ow.app.core;

import android.util.Log;

import com.ow.app.util.IoUtil;
import com.ow.app.util.ProcessUtils;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Probes the local OpenClaw Gateway's {@code /healthz} liveness endpoint, verifies that
 * the bundled Control UI ({@code GET /}) serves 200 OK HTML, and pre-caches the initial
 * HTML document in {@link CoreRuntimeState} for instant first paint.
 */
public final class CoreReadyProbe {

    private static final String TAG = "CoreReadyProbe";
    public static final long READY_TIMEOUT_MS = 90_000L;

    private CoreReadyProbe() {
    }

    public static boolean probeOnce(int port, String gatewayToken) {
        // Step 1: Wait until OpenClaw's /healthz answers HTTP 200
        HttpURLConnection healthConn = null;
        boolean healthy = false;
        try {
            healthConn = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/healthz").openConnection();
            healthConn.setInstanceFollowRedirects(false);
            healthConn.setRequestMethod("GET");
            healthConn.setConnectTimeout(1500);
            healthConn.setReadTimeout(2500);
            int code = healthConn.getResponseCode();
            healthy = (code == 200);
        } catch (Exception e) {
            Log.d(TAG, "healthz retry: " + e.getMessage());
        } finally {
            if (healthConn != null) {
                healthConn.disconnect();
            }
        }

        if (!healthy) {
            ProcessUtils.sleep(150);
            return false;
        }

        // Step 2: Pre-fetch Control UI root HTML (/) so WebView renders with zero extra round-trip
        HttpURLConnection uiConn = null;
        try {
            uiConn = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/").openConnection();
            uiConn.setInstanceFollowRedirects(true);
            uiConn.setRequestMethod("GET");
            uiConn.setConnectTimeout(2000);
            uiConn.setReadTimeout(4000);
            uiConn.setRequestProperty("Accept", "text/html,application/xhtml+xml");
            int status = uiConn.getResponseCode();
            if (status == 200) {
                String ct = uiConn.getContentType();
                if (ct != null && ct.toLowerCase().contains("text/html")) {
                    try (InputStream in = uiConn.getInputStream()) {
                        String html = IoUtil.readAll(in, "UTF-8");
                        if (html != null && !html.isEmpty()) {
                            CoreRuntimeState.setCachedInitialHtml(html);
                        }
                    } catch (Exception ignored) {
                    }
                }
                return true;
            }
        } catch (Exception e) {
            Log.d(TAG, "control-ui root retry: " + e.getMessage());
        } finally {
            if (uiConn != null) {
                uiConn.disconnect();
            }
        }

        ProcessUtils.sleep(150);
        return false;
    }

    public static void warmDefaultWorkspace(int port, String token, File workspaceDir) {
        if (workspaceDir != null && !workspaceDir.isDirectory()) {
            workspaceDir.mkdirs();
        }
    }

    public static String mintSessionToken(int port, String gatewayToken) {
        return gatewayToken;
    }
}
