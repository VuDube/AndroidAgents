package com.ow.app.runtime;

import android.content.Context;
import android.os.Environment;
import android.util.Log;

import com.ow.app.util.AtomicFileWriter;
import com.ow.app.util.FileModeUtil;
import com.ow.app.util.IoUtil;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Seeds OpenClaw Android user configuration on launch:
 *  - ~/.openclaw/openclaw.json (gateway.mode=local, loopback, token auth, controlUi enabled,
 *    sandbox.mode=off, tools.exec.host=gateway — preserving all user channels/providers/MCPs)
 *  - ~/AGENTS.md & /storage/emulated/0/Documents/OpenClaw/AGENTS.md
 *  - ~/.openclaw/skills/{android-environment,docx,pdf,pptx,xlsx,...}
 *  - ~/.openclaw/{rules,plugins-hub,workspaces}
 *  - Convenience symlinks in $HOME (~/Storage -> /storage/emulated/0, ~/Documents, ~/Projects)
 *  - ~/.gitconfig (safe.directory = *)
 */
public final class OnboardingSeeder {

    private static final String TAG = "OnboardingSeeder";

    private OnboardingSeeder() {
    }

    public static void seed(Context context, File openclawDir, File projectsDir, int port, String gatewayToken) {
        try {
            File filesDir = context.getFilesDir();
            mkdirsQuiet(openclawDir);
            mkdirsQuiet(new File(openclawDir, "tmp"));
            mkdirsQuiet(projectsDir);
            mkdirsQuiet(new File(openclawDir, "skills"));
            mkdirsQuiet(new File(openclawDir, "rules"));
            mkdirsQuiet(new File(openclawDir, "plugins-hub"));
            mkdirsQuiet(new File(filesDir, ".agents"));
            try {
                android.system.Os.chmod(openclawDir.getAbsolutePath(), 0700);
                android.system.Os.chmod(new File(openclawDir, "tmp").getAbsolutePath(), 0700);
            } catch (Throwable ignored) {
            }

            seedOpenClawJson(openclawDir, port, gatewayToken);
            seedBundledAgentsMd(context, new File(filesDir, "AGENTS.md"));

            try {
                File extRoot = Environment.getExternalStorageDirectory();
                File defaultWs = new File(extRoot, "Documents/OpenClaw");
                if ((defaultWs.isDirectory() || defaultWs.mkdirs()) && defaultWs.canWrite()) {
                    File wsAgentsMd = new File(defaultWs, "AGENTS.md");
                    if (!wsAgentsMd.isFile()) {
                        seedBundledAgentsMd(context, wsAgentsMd);
                    }
                }
                ensureStorageSymlink(new File(filesDir, "Storage"), extRoot);
                ensureStorageSymlink(new File(filesDir, "Documents"), new File(extRoot, "Documents"));
                ensureStorageSymlink(new File(filesDir, "Projects"), defaultWs);
            } catch (Throwable ignored) {
            }

            seedOfficialBundledSkills(filesDir, new File(openclawDir, "skills"));
            ensureGitSafeDirectory(filesDir);
        } catch (Exception e) {
            Log.w(TAG, "OnboardingSeeder notice: " + e.getMessage());
        }
    }

    /**
     * Ensures ~/.openclaw/openclaw.json exists with valid Android loopback gateway defaults
     * without clobbering user-configured channels, models, API keys, or MCP servers.
     */
    private static void seedOpenClawJson(File openclawDir, int port, String gatewayToken) {
        File cfgFile = new File(openclawDir, "openclaw.json");
        JSONObject root = new JSONObject();
        boolean dirty = false;

        if (cfgFile.isFile() && cfgFile.length() > 0) {
            try (FileInputStream fis = new FileInputStream(cfgFile)) {
                String raw = IoUtil.readAll(fis, "UTF-8").trim();
                if (raw.startsWith("{")) {
                    root = new JSONObject(raw);
                } else {
                    dirty = true;
                }
            } catch (Exception e) {
                Log.w(TAG, "Existing openclaw.json not strict JSON (possibly JSON5); leaving intact: " + e.getMessage());
                return;
            }
        } else {
            dirty = true;
        }

        try {
            JSONObject gateway = root.optJSONObject("gateway");
            if (gateway == null) {
                gateway = new JSONObject();
                root.put("gateway", gateway);
                dirty = true;
            }
            if (!gateway.has("mode")) {
                gateway.put("mode", "local");
                dirty = true;
            }
            if (!gateway.has("port") || gateway.optInt("port", 0) <= 0) {
                gateway.put("port", port);
                dirty = true;
            }
            if (!gateway.has("bind")) {
                gateway.put("bind", "loopback");
                dirty = true;
            }

            JSONObject auth = gateway.optJSONObject("auth");
            if (auth == null) {
                auth = new JSONObject();
                gateway.put("auth", auth);
                dirty = true;
            }
            if (!auth.has("mode")) {
                auth.put("mode", "token");
                dirty = true;
            }
            if ("token".equals(auth.optString("mode", "token"))
                    && gatewayToken != null && !gatewayToken.isEmpty()
                    && !gatewayToken.equals(auth.optString("token", ""))) {
                auth.put("token", gatewayToken);
                dirty = true;
            }

            JSONObject controlUi = gateway.optJSONObject("controlUi");
            if (controlUi == null) {
                controlUi = new JSONObject();
                gateway.put("controlUi", controlUi);
                dirty = true;
            }
            if (!controlUi.has("enabled")) {
                controlUi.put("enabled", true);
                dirty = true;
            }

            // Docker is unavailable on unrooted Android: default sandbox off + host gateway execution
            JSONObject agents = root.optJSONObject("agents");
            if (agents == null) {
                agents = new JSONObject();
                root.put("agents", agents);
                dirty = true;
            }
            JSONObject defaults = agents.optJSONObject("defaults");
            if (defaults == null) {
                defaults = new JSONObject();
                agents.put("defaults", defaults);
                dirty = true;
            }
            JSONObject sandbox = defaults.optJSONObject("sandbox");
            if (sandbox == null) {
                sandbox = new JSONObject();
                defaults.put("sandbox", sandbox);
                dirty = true;
            }
            if (!sandbox.has("mode")) {
                sandbox.put("mode", "off");
                dirty = true;
            }

            JSONObject tools = root.optJSONObject("tools");
            if (tools == null) {
                tools = new JSONObject();
                root.put("tools", tools);
                dirty = true;
            }
            JSONObject exec = tools.optJSONObject("exec");
            if (exec == null) {
                exec = new JSONObject();
                tools.put("exec", exec);
                dirty = true;
            }
            if (!exec.has("host")) {
                exec.put("host", "gateway");
                dirty = true;
            }

            if (dirty) {
                AtomicFileWriter.writeText(cfgFile, root.toString(2) + "\n");
                try {
                    android.system.Os.chmod(cfgFile.getAbsolutePath(), 0600);
                } catch (Throwable ignored) {
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "seedOpenClawJson warning: " + e.getMessage());
        }
    }

    private static void ensureStorageSymlink(File link, File target) {
        try {
            if (target != null && !link.exists()) {
                android.system.Os.symlink(target.getAbsolutePath(), link.getAbsolutePath());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void seedBundledAgentsMd(Context ctx, File dst) {
        try (InputStream in = ctx.getAssets().open(RuntimePaths.SEED_ASSET + "/AGENTS.md")) {
            String raw = IoUtil.readAll(in, "UTF-8");
            String pkg = ctx.getPackageName();
            if (!"com.ow.app".equals(pkg)) {
                raw = raw.replace("com.ow.app", pkg);
            }
            if (!dst.isFile() || dst.length() == 0) {
                AtomicFileWriter.writeText(dst, raw);
            }
        } catch (Exception e) {
            Log.w(TAG, "cannot seed AGENTS.md: " + e.getMessage());
        }
    }

    private static void seedOfficialBundledSkills(File filesDir, File skillsDstDir) {
        File bundledRoot = new File(filesDir, "runtime/bundled-skills");
        if (!bundledRoot.isDirectory()) {
            return;
        }
        File[] children = bundledRoot.listFiles();
        if (children == null) {
            return;
        }
        for (File skillDir : children) {
            if (!skillDir.isDirectory()) continue;
            File dst = new File(skillsDstDir, skillDir.getName());
            if (!dst.exists()) {
                copyRecursiveQuiet(skillDir, dst);
            }
        }
    }

    private static void copyRecursiveQuiet(File src, File dst) {
        if (src.isDirectory()) {
            mkdirsQuiet(dst);
            File[] items = src.listFiles();
            if (items != null) {
                for (File it : items) {
                    copyRecursiveQuiet(it, new File(dst, it.getName()));
                }
            }
        } else if (src.isFile()) {
            try (FileInputStream in = new FileInputStream(src);
                 FileOutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void ensureGitSafeDirectory(File filesDir) {
        try {
            File gitconfig = new File(filesDir, ".gitconfig");
            if (!gitconfig.isFile()) {
                AtomicFileWriter.writeText(gitconfig, "[safe]\n\tdirectory = *\n");
            } else {
                try (FileInputStream fis = new FileInputStream(gitconfig)) {
                    String txt = IoUtil.readAll(fis, "UTF-8");
                    if (!txt.contains("directory = *")) {
                        AtomicFileWriter.writeText(gitconfig, txt + "\n[safe]\n\tdirectory = *\n");
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void mkdirsQuiet(File d) {
        if (d != null && !d.isDirectory()) {
            d.mkdirs();
        }
    }
}
