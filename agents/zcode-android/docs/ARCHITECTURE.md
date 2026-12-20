# Architecture Specification: ZCode for Android (`com.zc.ide`)

1. **Layer 1 — Android Java 8 Host, Keystore Vault & Native Rust Bootstrap (`app/src/main/` + `tools/rust-bootstrap/`):**
   - `targetSdkVersion 28` (`minSdkVersion 28`) permits direct kernel `execve()` of `runtime/bin/node.elf` and Bionic userspace binaries (`usr/bin/*`) without Android 10+ `W^X` SELinux blocks.
   - `SecretStore` seals a persistent 32-byte master key inside hardware-backed **Android Keystore AES-256-GCM** and injects it exclusively in memory via `ZCODE_CREDENTIAL_SECRET`, replacing desktop Linux D-Bus / `libsecret` (`@napi-rs/keyring`) natively with zero plaintext secrets on disk.
   - `libzc_bootstrap.so` (zero-dependency Rust JNI engine + `libzstd.so`) `mmap`s `ZIP_STORED` `.tar.zst` archives directly out of the installed APK, verifies SHA-256 in memory, extracts `zcode-core.tar.zst` and `bootstrap.tar.zst` in ~2–3s with symlink-safe `O_NOFOLLOW`/unlink guards, and rewrites 31-byte ELF prefixes in place.
   - `CoreServerService` + `CoreProcessSupervisor` supervise `zcode-host`, exchange the per-boot launch token (`/?token=...`) in `CoreReadyProbe` for ZCode's `zcode_lite_token` HttpOnly session cookie, verify `/api/server-info`, pre-cache root HTML, and wake `MainActivity`.

2. **Layer 2 — Capability-Hardened WebView, Platform Parity & OAuth (`web/` + `com.zc.ide.ui.webview`):**
   - `LocalAssetServer` injects a frozen `window.Android` facade, a per-session 256-bit `bridgeAuthToken`, `window.__ZC_HOST_THEME__`, and `/__zc_android_boot.js` into the authenticated root document while passing ZCode static Vite assets, `/api/*`, and `/ws` RPC WebSockets directly to loopback (`127.0.0.1:45207`).
   - Patched `@zcode/web` (`packages/web/src/platform/index.ts`) and `@zcode/server` (`packages/server/src/http.ts`) bridge Android SAF folder picking (`selectDirectory`), server-backed temporary text attachments (`/api/android/temp-attachment`), user-directory MCP management (`/api/android/mcp/{load,save}`), native Android notifications, Chrome Custom Tabs external/OAuth opening, and WebSocket background-resume recovery.
   - `OAuthManager` + `OAuthCallbackActivity` (`zcode://oauth-success`) support Z.ai, BigModel/Zhipu, Google, GitHub, and BYOK API keys seamlessly.

3. **Layer 3 — Direct-Execve Node v24 + Isolated `glibc 2.44` (`core/zcode-core.tar.zst`):**
   - `bin/node.elf` (Node.js `v24.22.3`) carries `PT_INTERP=/data/data/com.zc.ide/files/runtime/lib/ld-linux-aarch64.so.1` and `DT_RPATH=$ORIGIN/../lib` with V8 `NODE_COMPILE_CACHE` persistence and SELinux hardlink fallback (`android-preload.mjs`), running `@zcode/server` (`Hono` + `@hono/node-ws`), `@zcode/web` (`React 19` + `Vite`), `@zcode/cli` (`agent/zcode.cjs`), `node:sqlite`, and `node-pty` (`@lydell/node-pty-linux-arm64`) natively on ARM64 with zero Electron.

4. **Layer 4 — 10-Byte Parity Bionic Userspace & Live GitHub Android ARM64 Marketplace (`env/` + `~/.zcode/`):**
   - `len("com.zc.ide") == len("com.termux") == 10` enables zero-PRoot native execution of `bash`, `git`, `rg`, `zc-box` (Rust multicall `pkg`, `zc-daemon`, `zc-fix-paths`, `zc-notify`), `clang`, `rust`, `python`, and `rish` (`agy-adb-bridge` / Shizuku).
   - Native UI integrations inside ZCode's own React screens: **Settings → General** (live GitHub Releases OTA updater), **Settings → Appearance** (Pure Black OLED mode), and **Plugin Marketplace → Android ARM64** (live catalog sync from `Yhoanes/antigravity-android-plugins/main/catalog.json` with dynamic SHA-256 verification and automatic syncing into `~/.zcode/cli/config.json`, `~/.agents/mcp.json`, and `~/.zcode/skills/`).
