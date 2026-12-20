package com.ow.app.runtime;

import android.content.Context;

import com.ow.app.core.CoreEnvironment;
import com.ow.app.core.CoreRuntimeState;
import com.ow.app.security.SecretStore;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RuntimeManager {

    public static final String CORE_VERSION = RuntimeConfig.CORE_VERSION;

    private final Context appContext;
    private final String gatewayToken;
    private final RuntimePaths paths;
    private final NetworkMonitorHolder network;
    private final AtomicBoolean envInstallStarted = new AtomicBoolean(false);

    public RuntimeManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.gatewayToken = SecretStore.getOrCreateCredentialSecret(this.appContext);
        this.paths = new RuntimePaths(context);
        this.network = new NetworkMonitorHolder(context);
    }

    public Context appContext() {
        return appContext;
    }

    public int getHttpsPort() {
        return RuntimeConfig.httpsPort(appContext);
    }

    /** Persistent hardware-sealed 256-bit OpenClaw Gateway token (stored in AndroidKeyStore). */
    public String getCsrfToken() {
        return gatewayToken;
    }

    public String getGatewayToken() {
        return gatewayToken;
    }

    public File getRuntimeDir() {
        return paths.getRuntimeDir();
    }

    public File getWebDir() {
        return paths.getWebDir();
    }

    public File getBinDir() {
        return paths.getBinDir();
    }

    public File getLibDir() {
        return paths.getLibDir();
    }

    public File getNodeLibDir() {
        return paths.getNodeLibDir();
    }

    public File getCertFile() {
        return paths.getCertFile();
    }

    public File getOpenClawDir() {
        return paths.getOpenClawDir();
    }

    public File getAppDataDir() {
        return paths.getAppDataDir();
    }

    public File getProjectsDir() {
        return paths.getProjectsDir();
    }

    public File getDefaultWorkspaceDir() {
        return paths.getDefaultWorkspaceDir();
    }

    public synchronized void installCore() {
        CoreInstaller.installCore(this);
    }

    public void installEnvSync() {
        EnvInstallScheduler.ensureInstalled(this, envInstallStarted);
    }

    public void installEnvInBackground() {
        EnvInstallScheduler.schedule(this, envInstallStarted);
    }

    /** Command to boot the standalone OpenClaw Gateway + Control UI on loopback. */
    public String[] coreCommand() {
        File core = new File(getBinDir(), RuntimePaths.CORE_NAME);
        if (!core.isFile()) {
            throw new IllegalStateException("OpenClaw host launcher missing: " + core);
        }
        File ws = getDefaultWorkspaceDir();
        List<String> cmd = new ArrayList<>();
        cmd.add(core.getAbsolutePath());
        cmd.add("--port");
        cmd.add(String.valueOf(getHttpsPort()));
        cmd.add("--bind");
        cmd.add("loopback");
        cmd.add("--workspace");
        cmd.add(ws != null ? ws.getAbsolutePath() : appContext.getFilesDir().getAbsolutePath());
        cmd.add("--token");
        cmd.add(gatewayToken);
        return cmd.toArray(new String[0]);
    }

    public void applyEnvironment(ProcessBuilder pb) {
        CoreEnvironment.apply(this, pb);
    }

    public void startNetworkMonitor() {
        network.start();
    }

    public synchronized void refreshNetwork() {
        writeNetworkConfig();
        if (CoreRuntimeState.serverUrl != null) {
            android.util.Log.d("RuntimeManager", "network changed; rewrote DNS config (gateway stays up)");
        } else {
            android.util.Log.d("RuntimeManager", "network changed; DNS config refreshed");
        }
    }

    public synchronized void writeNetworkConfig() {
        NetworkConfigWriter.write(appContext);
    }
}
