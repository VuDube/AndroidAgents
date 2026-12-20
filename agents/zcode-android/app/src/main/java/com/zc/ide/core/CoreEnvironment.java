package com.zc.ide.core;

import com.zc.ide.install.EnvInstaller;
import com.zc.ide.runtime.RuntimeManager;
import com.zc.ide.security.SecretStore;

import java.io.File;
import java.util.Map;

/** Builds the clean Android ARM64 ProcessBuilder environment for ZCode Host. */
public final class CoreEnvironment {

    private CoreEnvironment() {
    }

    public static void apply(RuntimeManager runtime, ProcessBuilder pb) {
        Map<String, String> env = pb.environment();
        File filesDir = runtime.appContext().getFilesDir();
        File bin = runtime.getBinDir();
        File cert = runtime.getCertFile();
        File zcodeDir = runtime.getZCodeDir();
        File appData = runtime.getOcDataDir();
        File prefix = EnvInstaller.prefix(runtime.appContext());
        File prefixBin = new File(prefix, "bin");
        File tmpDir = new File(prefix, "tmp");
        if (!tmpDir.isDirectory()) {
            tmpDir.mkdirs();
        }
        File localBin = new File(filesDir, ".local/bin");
        if (!localBin.isDirectory()) {
            localBin.mkdirs();
        }

        env.put("HOME", filesDir.getAbsolutePath());
        env.put("PREFIX", prefix.getAbsolutePath());
        env.put("TMPDIR", tmpDir.getAbsolutePath());
        env.put("ZCODE_DATA_BASE_DIR", filesDir.getAbsolutePath());
        env.put("ZCODE_HOME", zcodeDir.getAbsolutePath());
        env.put("ZCODE_ENV", "production");
        env.put("ZCODE_APP_VERSION", RuntimeManager.CORE_VERSION);
        env.put("ZCODE_ANDROID_LAUNCH_SIGNAL", "1");
        env.put("ZCODE_ANDROID_PKG", runtime.appContext().getPackageName());
        env.put("ZCODE_OAUTH_SCHEME", com.zc.ide.BuildConfig.OAUTH_SCHEME);
        env.put("ZCODE_SERVER_AUTH_TOKEN", runtime.getCsrfToken());

        // Hardware-backed Android Keystore AES-256-GCM master secret for ZCode's credential cipher
        // (replaces desktop Linux D-Bus / libsecret @napi-rs/keyring natively in memory).
        String credentialSecret = SecretStore.getOrCreateCredentialSecret(runtime.appContext());
        if (credentialSecret != null && credentialSecret.length() >= 32) {
            env.put("ZCODE_CREDENTIAL_SECRET", credentialSecret);
        }

        File defaultWs = runtime.getDefaultWorkspaceDir();
        if (defaultWs != null && defaultWs.isDirectory()) {
            env.put("ZCODE_SERVER_WORKSPACE", defaultWs.getAbsolutePath());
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
        env.put("ANTIGRAVITY_APP_DATA_DIR", appData.getAbsolutePath());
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

        String sysPath = env.get("PATH");
        // runtime/bin precedes usr/bin for processes launched from glibc node.elf (LD_LIBRARY_PATH unset)
        // so Bionic tools resolve through zc-box / runtime/bin bridges that restore LD_LIBRARY_PATH=$PREFIX/lib.
        String basePath = bin.getAbsolutePath()
                + File.pathSeparator + prefixBin.getAbsolutePath()
                + File.pathSeparator + localBin.getAbsolutePath();
        env.put("PATH", (sysPath == null || sysPath.isEmpty())
                ? basePath + ":/system/bin"
                : basePath + File.pathSeparator + sysPath);

        env.put("SHELL", new File(bin, "bash").getAbsolutePath());
        env.put("BROWSER", new File(bin, "xdg-open").getAbsolutePath());
        String chromeShim = new File(bin, "chrome").getAbsolutePath();
        env.put("CHROME_PATH", chromeShim);
        env.put("PUPPETEER_EXECUTABLE_PATH", chromeShim);
        env.put("TERM", "xterm-256color");
        env.put("COLORTERM", "truecolor");
        env.put("LANG", "C.UTF-8");
        File preloadMjs = new File(runtime.getRuntimeDir(), "zcode-app/android-preload.mjs");
        env.put("NODE_OPTIONS", "--import " + preloadMjs.getAbsolutePath());
        env.remove("LD_PRELOAD");
        env.remove("LD_LIBRARY_PATH");
    }
}
