package com.ow.app.core;

import com.ow.app.install.EnvInstaller;
import com.ow.app.runtime.RuntimeManager;

import java.io.File;
import java.util.Map;

/** Builds the clean Android ARM64 ProcessBuilder environment for the OpenClaw Gateway. */
public final class CoreEnvironment {

    private CoreEnvironment() {
    }

    public static void apply(RuntimeManager runtime, ProcessBuilder pb) {
        Map<String, String> env = pb.environment();
        File filesDir = runtime.appContext().getFilesDir();
        File bin = runtime.getBinDir();
        File cert = runtime.getCertFile();
        File ocDir = runtime.getOpenClawDir();
        File appData = runtime.getAppDataDir();
        File prefix = EnvInstaller.prefix(runtime.appContext());
        File prefixBin = new File(prefix, "bin");
        File tmpDir = new File(prefix, "tmp");
        if (!tmpDir.isDirectory()) {
            tmpDir.mkdirs();
        }
        File ocTmpDir = new File(tmpDir, "openclaw");
        if (!ocTmpDir.isDirectory()) {
            ocTmpDir.mkdirs();
        }
        File ocStateTmpDir = new File(ocDir, "tmp");
        if (!ocStateTmpDir.isDirectory()) {
            ocStateTmpDir.mkdirs();
        }
        tightenPrivateDir(tmpDir);
        tightenPrivateDir(ocTmpDir);
        tightenPrivateDir(ocDir);
        tightenPrivateDir(ocStateTmpDir);

        File localBin = new File(filesDir, ".local/bin");
        if (!localBin.isDirectory()) {
            localBin.mkdirs();
        }

        env.put("HOME", filesDir.getAbsolutePath());
        env.put("PREFIX", prefix.getAbsolutePath());
        env.put("TMPDIR", tmpDir.getAbsolutePath());
        env.put("TEMP", tmpDir.getAbsolutePath());
        env.put("TMP", tmpDir.getAbsolutePath());
        env.put("HOSTNAME", "openclaw-android");

        env.put("OPENCLAW_STATE_DIR", ocDir.getAbsolutePath());
        env.put("OPENCLAW_CONFIG_PATH", new File(ocDir, "openclaw.json").getAbsolutePath());
        env.put("OPENCLAW_GATEWAY_PORT", String.valueOf(runtime.getHttpsPort()));
        env.put("OPENCLAW_GATEWAY_BIND", "loopback");
        env.put("OPENCLAW_HEADLESS", "true");
        env.put("OPENCLAW_ANDROID_HOST", "1");
        env.put("OPENCLAW_ANDROID_BOOT_ID", computeBootStableUuid());
        env.put("OPENCLAW_ANDROID_PKG", runtime.appContext().getPackageName());
        env.put("OPENCLAW_OAUTH_SCHEME", com.ow.app.BuildConfig.OAUTH_SCHEME);
        env.put("OPENCLAW_NO_RESPAWN", "1");
        env.put("OPENCLAW_SKIP_UPDATE_CHECK", "1");
        // Match OpenClaw upstream Android policy: disable desktop-Linux native .node helpers
        // (openat2/copy_file_range/seccomp syscalls trigger Android seccomp SIGSYS) and mDNS
        env.put("FS_SAFE_NATIVE_MODE", "off");
        env.put("OPENCLAW_FS_SAFE_NATIVE_MODE", "off");
        env.put("PROC_SAFE_NATIVE", "off");
        env.put("OPENCLAW_DISABLE_BONJOUR", "1");

        String gwToken = runtime.getGatewayToken();
        if (gwToken != null && !gwToken.isEmpty()) {
            env.put("OPENCLAW_GATEWAY_TOKEN", gwToken);
        }

        File defaultWs = runtime.getDefaultWorkspaceDir();
        if (defaultWs != null && defaultWs.isDirectory()) {
            env.put("OPENCLAW_WORKSPACE", defaultWs.getAbsolutePath());
        }

        env.put("XDG_CONFIG_HOME", new File(filesDir, ".config").getAbsolutePath());
        env.put("XDG_DATA_HOME", new File(filesDir, ".local/share").getAbsolutePath());
        env.put("XDG_STATE_HOME", new File(filesDir, ".local/state").getAbsolutePath());
        File cacheRoot = new File(filesDir, ".cache");
        File v8CacheDir = new File(cacheRoot, "v8-compile-cache");
        if (!v8CacheDir.isDirectory()) {
            v8CacheDir.mkdirs();
        }
        env.put("XDG_CACHE_HOME", cacheRoot.getAbsolutePath());
        env.put("NODE_COMPILE_CACHE", v8CacheDir.getAbsolutePath());
        env.put("OPENCLAW_COMPILE_CACHE_DIR", v8CacheDir.getAbsolutePath());
        env.put("OPENCLAW_APP_DATA_DIR", appData.getAbsolutePath());
        env.put("GHIDRA_HEADLESS_MAXMEM", "768M");

        env.put("SSL_CERT_FILE", cert.getAbsolutePath());
        env.put("SSL_CERT_DIR", cert.getParentFile().getAbsolutePath());
        env.put("CURL_CA_BUNDLE", cert.getAbsolutePath());
        env.put("GIT_SSL_CAINFO", cert.getAbsolutePath());
        env.put("NODE_EXTRA_CA_CERTS", cert.getAbsolutePath());
        env.put("GIT_CONFIG_NOSYSTEM", "1");
        File gitCore = new File(prefix, "libexec/git-core");
        if (gitCore.isDirectory()) {
            env.put("GIT_EXEC_PATH", gitCore.getAbsolutePath());
        }

        File opensslCnf = new File(prefix, "etc/tls/openssl.cnf");
        if (opensslCnf.isFile()) {
            env.put("OPENSSL_CONF", opensslCnf.getAbsolutePath());
        }

        // Use a clean searchable PATH excluding Android 0750/SELinux-restricted system dirs
        // (e.g. /system/xbin, /vendor/bin, /apex/*/bin) whose EACCES breaks POSIX execvpe ENOENT probes.
        String basePath = bin.getAbsolutePath()
                + File.pathSeparator + prefixBin.getAbsolutePath()
                + File.pathSeparator + localBin.getAbsolutePath();
        env.put("PATH", basePath + ":/system/bin");

        env.put("SHELL", new File(bin, "bash").getAbsolutePath());
        env.put("BROWSER", new File(bin, "xdg-open").getAbsolutePath());
        String chromeShim = new File(bin, "chrome").getAbsolutePath();
        env.put("CHROME_PATH", chromeShim);
        env.put("PUPPETEER_EXECUTABLE_PATH", chromeShim);
        env.put("TERM", "xterm-256color");
        env.put("COLORTERM", "truecolor");
        env.put("LANG", "C.UTF-8");

        File preloadMjs = new File(runtime.getRuntimeDir(), "openclaw-app/android-preload.mjs");
        env.put("NODE_OPTIONS", "--import " + preloadMjs.getAbsolutePath());
        env.remove("LD_PRELOAD");
        env.remove("LD_LIBRARY_PATH");
    }

    private static void tightenPrivateDir(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return;
        }
        try {
            android.system.Os.chmod(dir.getAbsolutePath(), 0700);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Produces a deterministic RFC-4122 UUID stable across all processes/workers for the
     * current Android device boot (used when SELinux denies /proc/sys/kernel/random/boot_id).
     */
    private static String computeBootStableUuid() {
        try {
            long bootEpochBucket = (System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()) / 10_000L;
            String seed = "openclaw-android-boot:" + android.os.Build.FINGERPRINT + ":" + bootEpochBucket;
            return java.util.UUID.nameUUIDFromBytes(
                    seed.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        } catch (Throwable ignored) {
            return "00000000-0000-4000-8000-000000000001";
        }
    }
}
