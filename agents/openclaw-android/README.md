<div align="center">

  <br/>

  <img src="docs/assets/logo.png" alt="OpenClaw for Android Logo" width="96" height="96" style="border-radius: 22px; margin-bottom: 12px;" />

  <h1 align="center">OpenClaw for Android</h1>

  <p><font color="#7d8590">Standalone <b>OpenClaw (<code>v2026.12.1</code>)</b> multi-channel AI Gateway, Control UI, Agents, Skills, Templates, Code Mode &amp; native <b>ARM64 Android</b> APK — created and engineered by <a href="https://github.com/Yhoanes"><b>Yhoanes</b></a> (zero PRoot, zero Termux, zero Docker, zero Gradle).</font></p>

  <p>
    <code>v2026.12.1-r1</code> &nbsp;&bull;&nbsp;
    <code>Android 9.0+ (API 28+)</code> &nbsp;&bull;&nbsp;
    <code>Direct Kernel execve() ARM64</code> &nbsp;&bull;&nbsp;
    <code>Node v24.22.3 LTS + glibc 2.44</code> &nbsp;&bull;&nbsp;
    <code>Android Keystore AES-256-GCM</code> &nbsp;&bull;&nbsp;
    <code>Native Rust Zstd Bootstrap</code> &nbsp;&bull;&nbsp;
    <code>Live ARM64 MCP Catalog + RSA-4096 OTA</code>
  </p>

  <p align="center">
    <a href="https://yhoanes.github.io/openclaw-android/"><img src="https://img.shields.io/badge/Website-yhoanes.github.io-5e9eff?style=flat-square&amp;labelColor=0d1117" alt="Official Website" /></a>
    <a href="https://github.com/Yhoanes/openclaw-android/releases/latest"><img src="https://img.shields.io/github/v/release/Yhoanes/openclaw-android?label=APK%20Release&amp;color=d13c3c&amp;labelColor=0d1117&amp;style=flat-square" alt="Latest APK Release" /></a>
    <a href="https://discord.gg/BuMGkGCtBv"><img src="https://img.shields.io/badge/Discord-ARM64%20%26%20AI%20Lab-5865F2?style=flat-square&amp;logo=discord&amp;logoColor=white&amp;labelColor=0d1117" alt="Discord Community" /></a>
    <a href="https://yhoanes.github.io/#support"><img src="https://img.shields.io/badge/Sponsor-USDT%20%C2%B7%20Binance-4c8dff?style=flat-square&amp;logo=tether&amp;logoColor=white&amp;labelColor=0d1117" alt="Sponsor Project" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-BY--NC%20%2B%20Apache%202.0-34d399?style=flat-square&amp;labelColor=0d1117" alt="License" /></a>
  </p>

</div>

---

## Architectural Overview

**OpenClaw for Android (`com.ow.app`, `v2026.12.1-r1`)** runs the complete **OpenClaw `v2026.12.1` Gateway** (with **Code Mode**, **Tool Search**, **Templates**, and the redesigned Models catalog), its bundled **Control UI**, multi-agent orchestration, **Skills &amp; Plugins**, **Model Context Protocol (MCP)** servers, multi-channel messaging integrations (WhatsApp Baileys, Telegram, Discord, Slack, WebChat), `node:sqlite` + `sqlite-vec` vector memory, `@lydell/node-pty` terminal tools, and a full **10-byte prefix-aligned Android Bionic Linux userspace** (`/data/user/0/com.ow.app/files/usr`) natively on ARM64 Android phones and tablets.

Unlike remote companion apps that require a separate desktop or VPS running the Gateway, **OpenClaw for Android** executes the entire OpenClaw Gateway directly on-device via Linux kernel `execve()`: combining a zero-dependency **Native Rust + Zstandard JNI bootstrap engine (`libow_bootstrap.so`)**, an isolated **`Node.js v24.22.3 LTS` + `glibc 2.44`** ARM64 runtime (`PT_INTERP` + `$ORIGIN` RPATH + persistent V8 `NODE_COMPILE_CACHE`), hardware-backed **Android Keystore AES-256-GCM** token sealing, and the pure-Bionic Rust **`ow-box`** multicall toolkit.

> [!IMPORTANT]
> **10-Byte Native Prefix Parity (`com.ow.app` == `com.termux`):** By engineering an exact 10-byte Android package identifier (`com.ow.app` for production release, `com.ow.dev` for side-by-side dev builds), the embedded Bionic userspace preserves binary path-length parity with standard Bionic toolchains — enabling native execution of `bash`, `git`, `ripgrep`, `clang`, `rust`, `python`, `ffmpeg`, `chromium`, `ghidra`, and `ow-box` at full UFS storage speed with **zero `PRoot` syscall translation overhead**.

```mermaid
flowchart LR
    UI["Android WebView<br/>Official OpenClaw Control UI"]
    HOST["Java Host (com.ow.app)<br/>Keystore Vault + SAF + OAuth + OTA"]
    RUST["Rust JNI Engine (libow_bootstrap.so)<br/>mmap ZIP_STORED + Zstd + ELF Fixup"]
    CORE["Native ARM64 Gateway (127.0.0.1:18789)<br/>Node v24.22.3 LTS + glibc 2.44 + OpenClaw"]
    USR["Bionic Linux Userspace (usr/)<br/>ow-box, pkg, bash, rg, git, rish"]
    MCP["Live GitHub ARM64 MCP Hub<br/>Craft Anything, Video 3D, PeakCut, GitHub, ADB"]

    RUST -->|"~4s First Extract / <5ms Fast-Path"| CORE
    RUST -->|"10-Byte Prefix Parity"| USR
    UI <-->|"Keystore Auto-Auth Token + WS/HTTP"| CORE
    UI <-->|"256-Bit Token @JavascriptInterface"| HOST
    HOST -->|"OPENCLAW_GATEWAY_TOKEN (AES-256-GCM)"| CORE
    CORE -->|"Direct Kernel execve() + node-pty"| USR
    CORE <-->|"stdio / HTTP MCP + ~/.openclaw/skills"| MCP
    HOST -->|"Live catalog.json Sync + SHA-256"| MCP
```

---

## Visual Walkthrough

### 1. Live On-Device ARM64 Execution &amp; Integrated Panels
Chat directly with your local **OpenClaw ARM64 Gateway** on Android with full workspace execution, multi-model routing (Gemini, OpenAI, Anthropic, OpenRouter, or local endpoints), and instant access to **Side Chat**, **Files**, **Browser**, **Subagents**, **Processes**, **Deep Research**, and **Terminal**:

<p align="center">
  <img src="docs/assets/chat_panels.jpg" alt="OpenClaw for Android — Live ARM64 Host Session &amp; Quick Panels Drawer" width="48%" />
  &nbsp;
  <img src="docs/assets/agents_config.jpg" alt="OpenClaw for Android — Agent Identity, Model Selection &amp; Local ARM64 Workspace" width="48%" />
</p>

---

### 2. Native Android ARM64 MCP Catalog &amp; OpenClaw Plugins Store
Install compiled **ARM64 Rust MCP servers** in one tap directly inside **Settings &rarr; MCP** and **Settings &rarr; Plugins** (automatically registered in `~/.openclaw/openclaw.json` and `~/.openclaw/skills/`), alongside OpenClaw's built-in **Plugins**, **Skills**, and **Skill Workshop**:

<p align="center">
  <img src="docs/assets/mcp_arm64_catalog.jpg" alt="OpenClaw for Android — Live MCP Server (craft-anything) &amp; Native Android ARM64 MCP Catalog" width="48%" />
  &nbsp;
  <img src="docs/assets/plugins_marketplace.jpg" alt="OpenClaw for Android — OpenClaw Plugins, Skills &amp; Workshop Marketplace" width="48%" />
</p>

---

### 3. Complete Settings Parity &amp; Native RSA-4096 GitHub Releases OTA
Manage **Agents**, **Models**, **Channels**, **Memory**, **Automations**, **Secrets**, and **Approvals** with desktop-identical fidelity — plus a native **OpenClaw for Android OTA Updater** embedded directly in **Settings &rarr; Updates** that verifies our RSA-4096 production signing certificate against GitHub Releases (replacing the desktop npm updater):

<p align="center">
  <img src="docs/assets/settings_models.jpg" alt="OpenClaw for Android — Full Settings Navigation &amp; Multi-Provider Model Configuration" width="48%" />
  &nbsp;
  <img src="docs/assets/ota_updates.jpg" alt="OpenClaw for Android — Native RSA-4096 GitHub Releases OTA Updater in Settings" width="48%" />
</p>

---

## Core Engineering Pillars

| Subsystem | Technical Implementation |
| :--- | :--- |
| **Full On-Device OpenClaw `v2026.12.1` Gateway** | Runs the authentic OpenClaw Gateway (`openclaw gateway run --port 18789 --bind loopback --auth token`) with Code Mode, Tool Search, Templates, and bundled Control UI locally on `127.0.0.1:18789` inside a `ForegroundService` (`CoreServerService`) with `WakeLock`, automatic health probing (`/healthz`), and instant resume reconnection. |
| **Android 10–16+ &amp; Android 14 Seccomp Parity** | `minSdkVersion=28` / `targetSdkVersion=28` permits direct kernel `execve()` without `W^X` blocks. Bundles `android-preload.mjs` and reproducible OpenClaw host parity patches: `OPENCLAW_ANDROID_HOST=1` ancestor ownership trust, seccomp-safe `FS_SAFE_NATIVE_MODE=off` / `PROC_SAFE_NATIVE=off`, SELinux `linkat` `EACCES` atomic placeholder fallback, `/proc/self/ns/pid` &amp; `/proc/sys/kernel/random/boot_id` SQLite lock shims, and clean `LD_PRELOAD` isolation for Bionic child processes. |
| **Native Rust + Zstandard Bootstrap (`libow_bootstrap.so`)** | 16 KB page-aligned ARM64 JNI extractor that `mmap`s `ZIP_STORED` `.tar.zst` payloads directly out of the installed APK, verifies SHA-256 in memory, streams Zstandard extraction (`~4s` first install, `<5ms` stamp-verified fast-path on daily launches, plus independent `.web_installed` asset hash checks), and enforces `O_NOFOLLOW` / Zip-Slip guards. |
| **Hardware-Backed Keystore Vault (`SecretStore`)** | Generates and seals a persistent 256-bit `OPENCLAW_GATEWAY_TOKEN` inside hardware **Android Keystore (`AES-256-GCM`)**, auto-authenticating the embedded Control UI via `LocalAssetServer` while isolating the WebView bridge behind a per-session 256-bit constant-time `bridgeAuthToken`. |
| **Native 1-Tap ARM64 MCP Catalog** | Syncs live with [`Yhoanes/antigravity-android-plugins/main/catalog.json`](https://github.com/Yhoanes/antigravity-android-plugins) with SHA-256 archive verification, installs self-contained Rust ARM64 MCP servers into `~/.openclaw/plugins-hub/`, wires `mcp.servers` into `~/.openclaw/openclaw.json` + `~/.agents/mcp.json`, and syncs `SKILL.md` bundles into `~/.openclaw/skills/`. |
| **Pure-Bionic `ow-box` Userspace &amp; Native Addons** | Ships prebuilt `linux-arm64-gnu` addons (`@lydell/node-pty`, `@resvg/resvg-js`, `@ubjs/node`, `sqlite-vec`, `esbuild`) alongside Bionic `bash`, `git`, `ripgrep`, `curl`, `libow-go-dns.so`, `rish` (ADB Bridge / Shizuku), and the compiled Rust `ow-box` toolkit (`pkg`, `ow-daemon`, `ow-fix-paths`, `ow-notify`). |

---

## Native ARM64 MCP Plugins Catalog

Available directly inside **Settings &rarr; MCP** and **Settings &rarr; Plugins** (live-synced with [`Yhoanes/antigravity-android-plugins`](https://github.com/Yhoanes/antigravity-android-plugins)):

| Native ARM64 Plugin | Version | On-Device Capabilities |
| :--- | :---: | :--- |
| **Video Studio 3D (Rust)** | `v3.0.2` | 18 native Rust MCP tools + **Blender 5.0.0 Headless** (`Cycles` + `OpenImageDenoise`), `blender-3d-director` skill, 48 kHz music/SFX DSP &amp; `h264_mediacodec` 60 FPS GPU encoding. |
| **PeakCut Pro: Live &amp; AI Clipper** | `v1.0.0` | 12 native Rust MCP tools for live-stream clipping (YouTube, Twitch, Kick) &amp; `9:16` Shorts with `auto_face` speaker tracking, Split-Screen, karaoke captions &amp; offline `sherpa-onnx` ASR. |
| **Remotion Studio Android** | `v1.0.1` | 10 native Rust MCP tools + ported **Remotion `4.0.544`** engine (`musl` Rust compositor + Headless Chromium + `h264_mediacodec` GPU) for 60 FPS React/TypeScript video rendering. |
| **Craft Anything + Ghidra** | `v0.5.0` | **335 native Rust MCP tools** for ELF/PE/Mach-O, APK/DEX, `.NET`/NativeAOT, WASM, CUDA/PTX, ESP32/UF2, Godot `.pck` &amp; Unity IL2CPP reverse engineering + on-demand ARM64 **Ghidra 12.1.4**. |
| **CLI-Anything Studio &amp; Hub** | `v1.0.0` | 10 native Rust MCP tools + `cli-hub v0.4.1` to discover/install **103+ agent-native CLIs** in `<3s`, run Capability Matrices, and scaffold/validate PEP 420 harnesses. |
| **ARTEX Security Suite (3 Plugins)** | `v1.0.0` | **`artex-audit`** (Dual-Graph SQLite WAL + `127.0.0.1:8787` console), **`artex-recon`** (JS bundle/SPA RBAC/Shadow API recon), and **`artex-defense`** (Sigma, Suricata, MITRE ATT&amp;CK v16 &amp; forensic triage). |
| **Game Studio 2D/3D** | `v2.0.0` | 16 native Rust MCP tools + ARM64 `GDExtension` (`C++`/`Rust`) compiler + offline signed `.apk` builder and 120–144 FPS Vulkan profiler for **Godot 4.7**. |
| **Unity Studio Android** | `v1.0.0` | 13 native Rust MCP tools + ported **Unity CLI `v1.0.0`** for Unity 6.3 LTS URP 2D/3D scaffolding, YAML/GUID auditing, `$0` GameCI builds, and live `rish` debugging. |
| **GitHub MCP** | `v2.1.1` | 91 native ARM64 GitHub tools (repositories, PRs, code reviews, Issues, Actions CI/CD logs, security alerts) + native Bionic Git/GH OAuth bridge without Docker. |
| **ADB Bridge (Rust)** | `v1.0.1` | Standalone native Rust wireless ADB 6-digit pairing (`127.0.0.1:5555` offline TCP mode — no external Shizuku app required), zero-polling mDNS discovery &amp; anti-hang `rish`. |
| **Chrome DevTools MCP** | `v1.10.4` | Headless native ARM64 Chromium automation via Chrome DevTools Protocol (DOM snapshots, network inspection, screenshots &amp; Core Web Vitals auditing). |

---

## System Requirements

| Component | Minimum | Recommended |
| :--- | :--- | :--- |
| **OS Version** | Android 9.0 Pie (`API 28`) | Android 12 – 16+ (verified on Android 14 / HyperOS) |
| **CPU Architecture** | `arm64-v8a` (`aarch64`) | Snapdragon 870 / 8 Gen 1+ / Tensor G2+ / Dimensity 9000+ |
| **Memory (RAM)** | `4 GB` | `8 GB – 16 GB` (recommended for Ghidra, Blender, or Chromium) |
| **Free Storage** | `1.2 GB` (`180 MB` APK + extracted runtime) | `4 GB+` (for extra MCP toolchains &amp; workspaces) |
| **Root Access** | **Not Required** | Optional **ADB Bridge** plugin or **Shizuku** for `uid=2000(shell)` |

---

## Installation &amp; Quick Start

### Option A — Install Official Production Signed APK (OTA-Enabled)
1. Download `OpenClaw-v2026.12.1-r1.apk` from [**GitHub Releases**](https://github.com/Yhoanes/openclaw-android/releases/latest).
2. Install on your Android phone or tablet (all future releases upgrade seamlessly in-place with RSA-4096 certificate pinning without losing chats, API keys, or MCP servers):
   ```bash
   # Via ADB from PC:
   adb install -r -g OpenClaw-v2026.12.1-r1.apk
   ```
3. Launch **OpenClaw**. First launch extracts the ARM64 runtime in ~4 seconds and starts the local Gateway on `127.0.0.1:18789`.
4. Open **Settings &rarr; Models** (or the onboarding model setup screen) and connect your preferred AI provider (Google Gemini API, OpenAI, Anthropic, OpenRouter, or custom OpenAI-compatible endpoints).
5. *(Optional)* Open **Settings &rarr; MCP** or **Settings &rarr; Plugins** to install native ARM64 Rust MCP plugins in one tap, then tap **Restart Gateway**.

### Option B — Build From Source (Zero Gradle)

**OpenClaw for Android** compiles deterministically end-to-end **without Gradle or Android Studio** on Windows, Linux, macOS, or directly on-device on Android ARM64.

> [!NOTE]
> Because `core/openclaw-core.tar.zst` (`158 MB`) exceeds GitHub's 100 MB single-file limit, this repository stores it as three GitHub-safe 70 MB chunks (`core/openclaw-core.tar.zst.part-aa` .. `part-ac`) with a verified checksum (`core/openclaw-core.tar.zst.sha256`). Both `build.py` and `build.sh` automatically reassemble and SHA-256-verify it on first build — no Git LFS required.

Place your signing configuration **outside** the repository at `../.openclaw-keystore/keystore.env` (or export `OW_RELEASE_KEYSTORE_ENV=/path/to/keystore.env`):

```bash
git clone https://github.com/Yhoanes/openclaw-android.git
cd openclaw-android
```

**Windows / Cross-Platform (Python 3.14+ with built-in `compression.zstd`, JDK 17+, Android SDK build-tools):**
```powershell
# Production RSA-4096 signed APK -> dist/OpenClaw-v2026.12.1-r1.apk (com.ow.app, port 18789)
python build.py

# Side-by-Side Dev APK -> dist/OpenClaw-Dev-v2026.12.1-r1.apk (com.ow.dev, port 18790)
python build.py --dev
```

**Linux / On-Device Android ARM64:**
```bash
bash build.sh        # Production release APK (com.ow.app, port 18789)
bash build.sh --dev  # Side-by-side dev APK (com.ow.dev, port 18790)
```

---

## Signing Certificate Fingerprint (Production Release)

Official release APKs are signed with **APK Signature Schemes v1 + v2 + v3** using a dedicated **RSA-4096** production keystore stored strictly outside this repository:

- **Package ID:** `com.ow.app` (`versionCode=202612011`, `versionName=2026.12.1-r1`)
- **Key Algorithm:** RSA 4096-bit, APK Signature Schemes **v1 + v2 + v3**
- **Certificate DN:** `CN=OpenClaw Android Release, OU=ARM64, O=OpenClaw Android, C=US`
- **SHA-256:** `3F:D3:71:2C:0E:D0:66:30:A9:B4:32:B9:BC:45:63:6A:09:F4:8F:F8:DC:FC:70:36:97:CA:24:14:09:E2:3E:17`
- **SHA-1:** `30:C1:83:95:22:65:14:BC:CD:7F:B3:73:29:8B:A1:33:D6:4A:89:76`

> Keystore binaries and credential files (`*.p12`, `*.jks`, `*.keystore`, `keystore.env`, `signing.env`) are excluded via `.gitignore` and are never committed to this repository.

---

## Frequently Asked Questions

**Does OpenClaw for Android require Root, Termux, PRoot, or a remote VPS?**  
No. The entire OpenClaw Gateway, Node.js v24.22.3 LTS runtime, SQLite vector database, and Bionic Linux userspace execute **100% locally on your Android device** inside `com.ow.app` with zero root and zero external server requirements.

**Does the Profile (`P`) section require signing into a cloud account?**  
No. OpenClaw's **Profile** section stores your local owner display name and preferences inside your on-device SQLite database (`~/.openclaw/`). No external OpenClaw cloud login is required — you only configure your chosen AI model provider API key or OAuth.

**How do OTA updates work?**  
Open **Settings &rarr; Updates** (`/settings/updates`) and tap **Check for updates**. The native Android updater queries [GitHub Releases](https://github.com/Yhoanes/openclaw-android/releases), verifies that the downloaded APK is signed by the exact same RSA-4096 certificate as your installed build, and upgrades in-place without losing your chats, API keys, channels, or installed MCP plugins.

---

## Repository Structure

```text
openclaw-android/
├── app/src/main/           # Hardened Java Android Host (com.ow.app), Keystore Vault, OAuth, SAF & OTA
├── build.py                # Deterministic 12-phase cross-platform zero-Gradle APK builder
├── build.sh                # Deterministic 12-phase Linux / on-device shell APK builder
├── build/                  # Modular build phases (00-dev .. 09b-verify) & BuildConfig generator
├── config/                 # Centralized identity (app.env), paths & default Android AGENTS.md
├── core/                   # 70 MB chunked ARM64 OpenClaw core (.tar.zst.part-* + .sha256), certs, skills & shims
├── dist/                   # Output directory for aligned & v1/v2/v3-signed APKs (gitignored)
├── docs/                   # Architecture specification (ARCHITECTURE.md), logo & screenshots (docs/assets/)
├── env/                    # Bionic Linux bootstrap.tar.zst, Rust ow-box source/binary, libow-go-dns & pkg
├── scripts/                # Reproducible OpenClaw ARM64 core & Android parity packer (pack_openclaw_core.py)
├── tools/                  # Self-contained android.jar, r8.jar & Rust JNI extractor (tools/rust-bootstrap)
└── web/                    # Control UI mobile bridge (__ow_android_boot.js) & ARM64 MCP catalog
```

---

## License, Copyright &amp; Attribution Terms

**Copyright &copy; 2026 [Yhoanes](https://github.com/Yhoanes)** — Created and engineered by **Yhoanes**. All rights reserved over the standalone Android host architecture, hardware Android Keystore vault integration, native Rust `libow_bootstrap.so` Zstandard bootstrap engine, `ow-box` multicall runtime, capability-hardened WebView &amp; OAuth integration, live GitHub ARM64 MCP catalog integration, zero-Gradle build pipeline, documentation, visual assets, and compiled APK distributions.

Built upon upstream open-source **OpenClaw** ([`openclaw/openclaw`](https://github.com/openclaw/openclaw), MIT License). See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`LICENSE`](LICENSE), and [`NOTICE`](NOTICE) for full technical architecture, licensing, and third-party notices:

* **Mandatory Attribution (`BY`):** Any copy, fork, redistribution, modified version, derivative work, or binary/APK distribution **must** retain the [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE) files intact, prominently credit **Yhoanes** as the original creator and author of **OpenClaw for Android**, and include a visible link to [https://github.com/Yhoanes/openclaw-android](https://github.com/Yhoanes/openclaw-android).
* **Strict Non-Commercial Use Only (`NC`):** Selling, monetizing, charging any fee/subscription/paywall, commercial hardware/software bundling, or commercial distribution of this software, modified versions, or its compiled APK binaries is **strictly prohibited** without prior written authorization from **Yhoanes**.

<div align="center">
  <p><font color="#7d8590">Copyright &copy; 2026 <a href="https://github.com/Yhoanes">Yhoanes</a> &nbsp;&bull;&nbsp; <a href="LICENSE">Non-Commercial &amp; Mandatory Attribution License (BY-NC)</a></font></p>
</div>
