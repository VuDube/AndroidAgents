<div align="center">

  <br/>

  <img src="docs/assets/logo.png" alt="ZCode for Android Logo" width="96" height="96" style="border-radius: 22px; margin-bottom: 12px;" />

  <h1 align="center">ZCode for Android</h1>

  <p><font color="#7d8590">Standalone <b>ZCode (<code>zai-org/ZCode v4.2.0</code>)</b> autonomous coding agent IDE &amp; native <b>ARM64 Android</b> APK — created and engineered by <a href="https://github.com/Yhoanes"><b>Yhoanes</b></a> (zero PRoot, zero Electron, zero cloud relay, zero Gradle).</font></p>

  <p>
    <code>v4.2.0-r1</code> &nbsp;&bull;&nbsp;
    <code>Android 9.0+ (API 28+)</code> &nbsp;&bull;&nbsp;
    <code>Direct Kernel execve() ARM64</code> &nbsp;&bull;&nbsp;
    <code>Android Keystore AES-256-GCM</code> &nbsp;&bull;&nbsp;
    <code>Native Rust Zstd Bootstrap (~2.5s)</code> &nbsp;&bull;&nbsp;
    <code>Auto-Sync ARM64 Plugin Marketplace (17 Plugins)</code> &nbsp;&bull;&nbsp;
    <code>11 Languages (Español + العربية RTL)</code>
  </p>


  <!-- arm64-suite-badges -->
  <p align="center">
    <a href="https://yhoanes.github.io/zcode-android/"><img src="https://img.shields.io/badge/Website-yhoanes.github.io-5e9eff?style=flat-square&amp;labelColor=0d1117" alt="Official Website" /></a>
    <a href="https://github.com/Yhoanes/zcode-android/releases/latest"><img src="https://img.shields.io/github/v/release/Yhoanes/zcode-android?label=APK%20Release&amp;color=34d399&amp;labelColor=0d1117&amp;style=flat-square" alt="Latest APK Release" /></a>
    <a href="https://discord.gg/BuMGkGCtBv"><img src="https://img.shields.io/badge/Discord-ARM64%20%26%20AI%20Lab-5865F2?style=flat-square&amp;logo=discord&amp;logoColor=white&amp;labelColor=0d1117" alt="Discord Community" /></a>
    <a href="https://yhoanes.github.io/#support"><img src="https://img.shields.io/badge/Sponsor-USDT%20%C2%B7%20Binance-4c8dff?style=flat-square&amp;logo=tether&amp;logoColor=white&amp;labelColor=0d1117" alt="Sponsor Project" /></a>
  </p>

  <br/>

  <img src="docs/assets/home_workspace.jpg" alt="ZCode for Android — Full-Width Autonomous Coding Workspace on Android" width="60%" />

</div>

<br/>

---

## Architectural Overview

**ZCode for Android (`v4.2.0-r1`)** brings the full open-source **ZCode (`@zcode/server` + `@zcode/web` + `@zcode/cli`)** autonomous coding agent workspace directly to Android phones and tablets as a self-contained `84 MB` native APK (`com.zc.ide`).

Instead of slow `proot-distro` containers, emulated Linux VMs, or remote desktop relays, **ZCode for Android** executes directly on mobile ARM64 silicon via Linux kernel `execve()`: combining a zero-dependency **Native Rust + Zstandard JNI bootstrap engine (`libzc_bootstrap.so`)**, an isolated `Node.js v24.22.3 LTS` ARM64 runtime (`PT_INTERP` + `$ORIGIN` RPATH + `node:sqlite` + `@lydell/node-pty-linux-arm64` + persistent V8 `NODE_COMPILE_CACHE`), hardware-backed **Android Keystore AES-256-GCM** credential encryption, and a full **10-byte parity Android Bionic Linux userspace** (`/data/user/0/com.zc.ide/files/usr`) powered by **`zc-box`**.

> [!IMPORTANT]
> **10-Byte Native Prefix Parity (`com.zc.ide` == `com.termux`):** By engineering an exact 10-byte Android package identifier (`com.zc.ide` for release, `com.zc.dev` for side-by-side dev builds), the embedded Bionic userspace preserves binary path-length parity with standard Bionic packages — enabling native execution of `bash`, `git`, `ripgrep`, `clang`, `rust`, `python`, `nodejs`, `ffmpeg`, `ghidra`, and `openjdk-21` at physical UFS storage speeds with **zero `PRoot` syscall translation overhead**.

```mermaid
flowchart LR
    UI["Android WebView<br/>Official ZCode Web UI (React 19)"]
    HOST["Java Host (com.zc.ide)<br/>Keystore Vault + SAF + OAuth + OTA"]
    RUST["Rust JNI Engine (libzc_bootstrap.so)<br/>mmap ZIP_STORED + Zstd + ELF Fixup"]
    CORE["Native ARM64 Engine (127.0.0.1:45207)<br/>Node v24.22.3 + @zcode/server + @zcode/cli"]
    USR["Bionic Linux Userspace (usr/)<br/>zc-box, pkg, bash, rg, git, rish"]
    MCP["Live GitHub ARM64 Marketplace<br/>Craft Anything, Video, Game, ADB, GitHub"]

    RUST -->|"~2.5s Cold Extract"| CORE
    RUST -->|"31-Byte Prefix Rewrite"| USR
    UI <-->|"HttpOnly zcode_lite_token + WS RPC"| CORE
    UI <-->|"256-Bit Token @JavascriptInterface"| HOST
    HOST -->|"Keystore ZCODE_CREDENTIAL_SECRET"| CORE
    CORE -->|"Direct Kernel execve() + node-pty"| USR
    CORE <-->|"stdio / HTTP MCP + ~/.zcode/skills"| MCP
    HOST -->|"Live catalog.json Sync + SHA-256"| MCP
```

---

## Core Engineering Pillars

| Subsystem | Technical Implementation |
| :--- | :--- |
| **Desktop-Identical ZCode Experience (`v4.2.0`)** | Runs the authentic `@zcode/web` React 19 UI, `@zcode/server` (`Hono` + `@hono/node-ws`), and `@zcode/cli` (`zcode.cjs`) locally on `127.0.0.1:45207` — complete with `GLM-5.4`, `Gemini 4`, `MiniMax M4` &amp; hardened BYOK Custom Providers (OpenAI, Anthropic, OpenRouter, Groq, DeepSeek, Mistral, Ollama), **11 native UI languages** (including **Español `es-ES`** &amp; **Arabic `العربية` / `ar-SA` BiDi RTL**), interactive permission prompts, subagents, skills, automations, integrated PTY terminal, usage analytics, and a collapsible mobile-first sidebar. |
| **Hardware-Backed Android Keystore Vault** | Replaces desktop Linux D-Bus / `libsecret` (`@napi-rs/keyring`) natively with `SecretStore.java` — sealing a persistent 32-byte master key inside hardware **Android Keystore AES-256-GCM** and passing it exclusively in memory via `ZCODE_CREDENTIAL_SECRET` with zero plaintext secrets on disk. |
| **Native Rust + Zstandard Bootstrap (`libzc_bootstrap.so`)** | Memory-maps (`mmap` + `MADV_SEQUENTIAL`) `ZIP_STORED` `.tar.zst` archives directly from the APK, verifies SHA-256 in memory, streams Zstandard decompression, and performs in-place 31-byte ELF & shebang prefix fixups in **~2–3 seconds** on first launch (`< 1 ms` manifest-stamp fast-path on daily boots). |
| **Native UI Integrations (Zero Floating Overlays)** | **App Updates (OTA)** live directly inside **Settings &rarr; General** (plus ZCode's native top-bar update dialog), **Pure Black Mode (OLED)** lives inside **Settings &rarr; Appearance**, and **Android ARM64 Plugins** live inside ZCode's native **Plugin Marketplace** — with zero floating buttons or debug clutter. |
| **Auto-Synced Live ARM64 Plugin Marketplace** | Syncs automatically against [`Yhoanes/antigravity-android-plugins/main/catalog.json`](https://github.com/Yhoanes/antigravity-android-plugins) with cache-busted live GitHub checks, background auto-updates for installed plugins (with 1-tap `Actualizar` / `Update all`), dynamic SHA-256 verification, and automatic MCP/SKILL wiring into `~/.zcode/cli/config.json`, `~/.agents/mcp.json`, and `~/.zcode/skills/`. |
| **Native Bionic `zc-box` Userspace &amp; OAuth** | Pure-Bionic ARM64 Rust multicall toolkit (`pkg`, `zc-daemon`, `zc-fix-paths`, `zc-notify`), `rg`, `bash`, `git`, `rish` (ADB Bridge / Shizuku), Android SAF folder picker, and Chrome Custom Tabs OAuth (`zcode://oauth-success`) for Z.ai, BigModel, Google, GitHub, and custom providers. |

---

## Visual Walkthrough

### 1. Autonomous MCP Execution, Interactive Approvals &amp; `glm-5.4 Max` Analysis
Run native ARM64 MCP tools directly on-device with ZCode's native **Permission required** approval prompts, autonomous mode switching, and rich Markdown/table rendering:

<p align="center">
  <img src="docs/assets/mcp_live_approval.jpg" alt="ZCode for Android — Live MCP Tool Approval Prompt" width="48%" />
  &nbsp;
  <img src="docs/assets/agent_analysis_glm54.jpg" alt="ZCode for Android — glm-5.4 Max Native Binary Analysis Output" width="48%" />
</p>

---

### 2. Native Plugin Marketplace (`Android ARM64` Live GitHub Sync)
Browse, search, refresh, install, toggle, and remove **Native Android ARM64 MCP Plugins** directly inside ZCode's own **Plugin Marketplace** — live-synced with [`Yhoanes/antigravity-android-plugins`](https://github.com/Yhoanes/antigravity-android-plugins) so newly published plugins appear automatically without rebuilding the APK:

<p align="center">
  <img src="docs/assets/plugin_marketplace.jpg" alt="ZCode for Android — Native Plugin Marketplace with Android ARM64 Plugins" width="60%" />
</p>

| Native ARM64 Plugin | Version | Capabilities on Android |
| :--- | :---: | :--- |
| **AGY Video Studio 3D (Rust)** | `v3.0.2` | 18 native Rust MCP tools + **Blender 5.0.0 Headless** (`Cycles` + `OpenImageDenoise`), `blender-3d-director` skill, 48 kHz Rust music/SFX DSP, `h264_mediacodec` 60 FPS GPU encode, CapCut &amp; Shizuku. |
| **PeakCut Pro: Live &amp; AI Clipper** | `v1.0.0` | 12 native Rust MCP tools for hot live-stream clipping (YouTube, Twitch &amp; Kick while live) &amp; `9:16` Shorts with `auto_face` speaker tracking, Split-Screen, karaoke captions &amp; offline `sherpa-onnx`. |
| **Remotion Studio Android** | `v1.0.1` | 10 native Rust MCP tools + ported **Remotion `4.0.544`** engine (`musl` Rust compositor + Headless Chromium + `h264_mediacodec` GPU) to program and render 60 FPS React/TypeScript videos. |
| **Craft Anything + Ghidra** | `v0.5.0` | **335 native Rust MCP tools** (`<50 MB` RAM) for ELF/PE/Mach-O, APK/DEX, `.NET`/NativeAOT, WASM, ESP32/UF2, Godot `.pck`, Unity IL2CPP &amp; GameCube/Wii `.dol` + on-demand ARM64 **Ghidra 12.1.4**. |
| **CLI-Anything Studio &amp; Hub** | `v1.0.0` | 10 native Rust MCP tools + `cli-hub v0.4.1` to browse/install **103+ agent-native CLIs** in `<3s`, run Capability Matrices, and scaffold/validate PEP 420 harnesses (`52/52` checks). |
| **ARTEX Security Suite (3 Plugins)** | `v1.0.0` | **`artex-audit`** (Dual-Graph SQLite WAL + `127.0.0.1:8787` console), **`artex-recon`** (JS bundle/SPA RBAC/Shadow API recon), and **`artex-defense`** (Sigma, Suricata, MITRE ATT&amp;CK v16 &amp; host triage). |
| **Game Studio 2D/3D** | `v2.0.0` | 16 native Rust MCP tools + ARM64 `GDExtension` (`C++`/`Rust`) compiler + 100% local offline signed `.apk` builder and 120–144 FPS Vulkan profiler for **Godot 4.7**. |
| **Unity Studio Android** | `v1.0.0` | 13 native Rust MCP tools + ported **Unity CLI `v1.0.0`** for Unity 6.3 LTS URP 2D/3D scaffolding, deterministic `.meta`/YAML auditing, `$0` GameCI builds, and live `rish` debugging. |
| **AGY ADB Bridge** | `v1.0.1` | Standalone native Rust wireless ADB 6-digit pairing (`127.0.0.1:5555` offline TCP mode — **no external Shizuku app required**), zero-polling mDNS discovery, and 2s Shizuku fallback. |
| **GitHub MCP** | `v2.1.1` | 91 native ARM64 GitHub tools (repositories, PRs, code reviews, Issues, Actions CI/CD logs, security alerts) + native Bionic OAuth setup. |
| **Chrome DevTools MCP** | `v2.0.0` | Headless native ARM64 Chromium automation via Chrome DevTools Protocol (DOM snapshots, network inspection, screenshots, a11y/cookie/memory debugging &amp; Core Web Vitals). |
| **AGY Office Studio (Rust ARM64)** | `v1.0.0` | 12 native Bionic Rust MCP tools (zero Python, zero LibreOffice) for Word (`.docx`), Excel (`.xlsx` with live formulas), PowerPoint (`.pptx`), and PDF 1.4 with 6 profiles (APA 7, IEEE, Vancouver, Academic &amp; Corporate). |
| **AGY Device Hub (Rescue Bridge)** | `v1.0.0` | 14 native Rust MCP tools + `agy-hub` CLI: portable diagnostics &amp; rescue center for PCs (Windows/macOS/Linux over LAN, Tailscale, or USB Tethering), sibling Android phones (USB-C OTG / Wireless ADB), and UART consoles. |
| **Android CLI &amp; Science Suite** | `v1.0+` | On-device APK/DEX inspection, `logcat`/`dumpsys` telemetry, plus structured scientific computing &amp; research skills. |

---

### 3. Native MCP Servers, Skills &amp; Subagents
Every installed plugin registers its native `stdio` MCP server and `SKILL.md` bundles directly into ZCode's native **MCP Servers**, **Skills**, and **Subagents** managers:

<p align="center">
  <img src="docs/assets/settings_mcp_servers.jpg" alt="ZCode for Android — Live Native stdio MCP Server" width="32%" />
  <img src="docs/assets/settings_skills.jpg" alt="ZCode for Android — Synced Android &amp; Document Skills" width="32%" />
  <img src="docs/assets/settings_subagents.jpg" alt="ZCode for Android — Built-in &amp; Custom Subagents" width="32%" />
</p>

---

### 4. Native Appearance (Pure Black OLED), Models &amp; Usage Analytics
Full ZCode desktop configuration parity — **Appearance** (including native **Pure Black Mode (OLED)** synced to Android system bars &amp; adaptive icons), **Model Providers** (`Z.ai`, `Coding Plan`, and custom OpenAI/Anthropic-compatible API keys), **App Updates (OTA)** in **Settings &rarr; General**, and **Usage Stats**:

<p align="center">
  <img src="docs/assets/settings_appearance.jpg" alt="ZCode for Android — Appearance &amp; Pure Black Mode OLED" width="32%" />
  <img src="docs/assets/settings_models.jpg" alt="ZCode for Android — Model Providers &amp; Z.ai Plan" width="32%" />
  <img src="docs/assets/usage_stats.jpg" alt="ZCode for Android — Token Activity &amp; Model Usage Analytics" width="32%" />
</p>

---

## System Requirements

| Component | Minimum | Recommended |
| :--- | :--- | :--- |
| **OS Version** | Android 9.0 Pie (`API 28`) | Android 12 – 16+ |
| **CPU Architecture** | `arm64-v8a` (`aarch64`) | Snapdragon 8 Gen 1+ / Tensor G2+ / Dimensity 9000+ |
| **Memory (RAM)** | `4 GB` | `8 GB – 16 GB` (especially when running Ghidra 12.1.4, Blender, or Chromium) |
| **Free Storage** | `800 MB` (`84 MB` APK + extracted runtime) | `4 GB+` (for `clang`, `rust`, `python`, `openjdk-21`, and Ghidra) |
| **Root Access** | **Not Required** | Optional **AGY ADB Bridge** plugin (or **Shizuku**) for `uid=2000(shell)` |

---

## Installation &amp; Building From Source

### Option A — Install Official Signed Release APK (OTA-Enabled)
1. Download `ZCode-v4.2.0-r1.apk` from [**GitHub Releases**](https://github.com/Yhoanes/zcode-android/releases/latest).
2. Install on your Android phone or tablet (future releases update seamlessly in-place via **Settings &rarr; General &rarr; App Updates**):
   ```bash
   # Via ADB from PC:
   adb install -r ZCode-v4.2.0-r1.apk

   # Or on-device via AGY ADB Bridge / Shizuku:
   rish -c "pm install -r /sdcard/Download/ZCode-v4.2.0-r1.apk"
   ```

### Option B — Gradle-Free Deterministic Build Pipeline
**ZCode for Android** compiles end-to-end **without Gradle or Android Studio** — on Windows/Linux (`aarch64`/`x86_64`) or **directly on-device on Android** using `clang`, `rustc`, `zstd`, `aapt`, `javac`, `d8` (`r8.jar`), `zipalign`, and `apksigner`:

```bash
git clone https://github.com/Yhoanes/zcode-android.git
cd zcode-android

# Release APK -> dist/ZCode-v4.2.0-r1.apk (package: com.zc.ide, port: 45207)
bash build.sh

# Side-by-Side Dev APK -> dist/ZCode-Dev-v4.2.0-r1.apk (package: com.zc.dev, port: 45208)
bash build.sh --dev
```

---

## Frequently Asked Questions

**Does ZCode for Android require Root, Termux, or PRoot?**  
No. It runs **100% natively in Android userspace** inside its own standalone sandbox (`com.zc.ide`) with zero Termux dependency and zero `PRoot` overhead.

**How do updates work?**  
Official releases published on [GitHub Releases](https://github.com/Yhoanes/zcode-android/releases) are signed with the dedicated ZCode Android production RSA-4096 certificate. ZCode checks for updates automatically in the background (or manually via **Settings &rarr; General &rarr; App Updates**) and installs them in-place without losing your accounts, sessions, installed packages, or workspaces.

**How do newly published Android ARM64 plugins and plugin updates appear?**  
ZCode's **Plugin Marketplace** syncs live and cache-busted with [`Yhoanes/antigravity-android-plugins/main/catalog.json`](https://github.com/Yhoanes/antigravity-android-plugins) on startup, network reconnect, and app resume — automatically upgrading installed plugins in the background (with SHA-256 verification) and showing 1-tap `Actualizar` / `Update all` controls whenever new versions are published.

**Do I need the external Shizuku app for elevated `uid=2000(shell)` ADB features?**  
No. You can install the **AGY ADB Bridge** plugin directly from **Plugin Marketplace &rarr; Android ARM64**, pair once with Android's 6-digit Wireless Debugging code, and enjoy persistent `127.0.0.1:5555` shell access (even offline). Existing Shizuku installations are supported out of the box as well.

---

## Repository Structure

```text
zcode-android/
├── app/src/main/           # Hardened Java 8 Android Host (com.zc.ide), Keystore Vault, SAF, OAuth & OTA
├── build.sh                # Deterministic 12-phase Gradle-free APK build orchestrator
├── build/                  # Modular build phases (00-dev .. 09b-verify) & BuildConfig generator
├── config/                 # Centralized app identity (app.env), paths & tool declarations
├── core/                   # Zstd-compressed ARM64 ZCode core (zcode-core.tar.zst), certs, skills & shims
├── dist/                   # Output directory for aligned & v1/v2/v3-signed APKs (gitignored)
├── docs/                   # Architecture specification (ARCHITECTURE.md) & redacted UI screenshots
├── env/                    # Bionic Linux bootstrap.tar.zst, Rust zc-box source/binary & pkg
├── patches/                # Upstream ZCode Android parity patches (zcode-android-parity.patch)
├── tools/                  # On-device android.jar, r8.jar, and Rust JNI engine (tools/rust-bootstrap)
└── web/                    # Native platform bridge (__zc_android_boot.js) & offline ARM64 fallback catalog
```

---

## License, Copyright &amp; Attribution Terms

**Copyright &copy; 2026 [Yhoanes](https://github.com/Yhoanes)** — Created and engineered by **Yhoanes**. All rights reserved over the standalone Android host architecture, hardware Android Keystore vault integration, native Rust `libzc_bootstrap.so` Zstandard bootstrap engine, `zc-box` multicall runtime, capability-hardened WebView &amp; OAuth integration, live GitHub ARM64 Plugin Marketplace integration, build pipeline, documentation, visual assets, and compiled APK distributions.

Built upon upstream open-source **ZCode** ([`zai-org/ZCode`](https://github.com/zai-org/ZCode), Apache License 2.0). Pursuant to **Section 4 of the Apache License, Version 2.0**, **ZCode for Android** is licensed under the **Non-Commercial &amp; Mandatory Attribution License (`BY-NC`)** (see [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE)):

* **Mandatory Attribution (`BY`):** Any copy, fork, redistribution, modified version, derivative work, or binary/APK distribution **must** retain the [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE) files intact, prominently credit **Yhoanes** as the original creator and author of **ZCode for Android**, and include a visible link to [https://github.com/Yhoanes/zcode-android](https://github.com/Yhoanes/zcode-android).
* **Strict Non-Commercial Use Only (`NC`):** Selling, monetizing, charging any fee/subscription/paywall, commercial hardware/software bundling, or commercial distribution of this software, modified versions, or its compiled APK binaries is **strictly prohibited** without prior written authorization from **Yhoanes**.

<div align="center">
  <p><font color="#7d8590">Copyright &copy; 2026 <a href="https://github.com/Yhoanes">Yhoanes</a> &nbsp;&bull;&nbsp; <a href="LICENSE">Non-Commercial &amp; Mandatory Attribution License (BY-NC)</a></font></p>
</div>
