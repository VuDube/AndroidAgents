# AGENT-RUNTIME-DETAILS.md — What each vendored app actually contains

Every fact below was verified directly in the pinned upstream trees during the forensic audit (see `docs/FORENSIC-AUDIT.md`). This is the deep catalog of features, AI workflows, agentic capabilities, prompts, skills, plugins/connectors, APIs/MCP surfaces and integrations per app.

## Cross-fleet engineering constants (all five apps)

- **Native execution, zero isolation layers:** no PRoot, no Termux, no Docker, no root. The embedded Linux userspace is extracted from the bundled core archive into app-private storage and launched via direct kernel `execve()`. `TARGET_SDK=28` is deliberately fixed: Android 10–16+ permits direct `execve()` from app files dirs without W^X SELinux blocks (documented in each `config/app.env`).
- **10-byte package-ID trick:** prod and dev package IDs are exactly 10 ASCII bytes (`len("com.termux") == 10`), enabling in-place ELF interpreter-prefix rewriting so glibc and Bionic binaries run unmodified — `com.ow.app`/`com.ow.dev`, `com.kl.ide`/`com.kl.dev`, `com.oc.ide`/`com.oc.dev`, `com.zc.ide`/`com.zc.dev`, `com.agy`/`com.agy.dev`.
- **Deterministic zero-Gradle builds:** `build.sh`/`build.py` source `build/lib/{log,flags,paths,prereqs}.sh` then run `build/phases/*.sh` in lexical order (00-dev → 09b-verify): config generation → core staging → rust bootstrap → runtime assembly → SHA-256 runtime manifest → web assets → R.java → javac → d8 (vendored `tools/r8.jar`) → package → zipalign → apksigner (v1+v2+v3) → verify (signature schemes, ELF integrity, Zstd/gzip payload magic, required-entry list).
- **Hardened WebView control UI:** per-app boot scripts (`__ow_android_boot.js`, `__kl_android_boot.js`, `__oc_android_boot.js`, `__zc_android_boot.js`) bridge the embedded agent runtime to Android (OAuth bridges, file bridge, share intents, PTY views).
- **Android Keystore AES-256-GCM** protects provider credentials on device; `CoreLogRedactor` actively scrubs token patterns (`ghp_/gho_/github_pat_`) from all logs — verified in source.
- **Side-by-side dev editions** (`--dev`) install next to production builds with distinct package IDs and ports.

## Per-app catalog

| | OpenClaw | Kilo | OpenCode | ZCode | Antigravity |
|---|---|---|---|---|---|
| Upstream platform | OpenClaw (OpenClaw Foundation / Peter Steinberger) | Kilo / Kilo Code (kilo.ai) | OpenCode (SST lineage, anomalyco) | ZCode agent IDE | Google Antigravity (Google LLC; independent port) |
| Version pin | 2026.12.1-r1 | 1.0.0-r2 (core 7.8.40) | 2.6.4-r1 | 4.2.0-r1 | 2.42.0 |
| Core payload | `openclaw-core.tar.zst` (Node v24.22.3 LTS + glibc 2.44, 3 split parts) | `kilo-core.tar.zst` (split parts) | `opencode.tar.xz` (**Pure Bionic** — no glibc, no binary patches) | `zcode-core.tar.zst` | `language_server.tar.xz` + glibc userspace |
| Rust engine | `ow-box` + `libow_bootstrap.so` (Zstd) | `kl-box` + `libkl_bootstrap.so` | `oc-box` (+ `opencode-pty`) | `zc-box` + `libzc_bootstrap.so` (compiled at build: `rustc --edition 2021 --crate-type cdylib`) | `agy-box` |
| Seed agent instructions (`core/seed/AGENTS.md`) | 19 lines | 16 lines | 111 lines | 27 lines | 164 lines |
| Bundled skills | android-environment, docx, draft-design-system, frontend-design, pdf, pdf-reading, pptx, xlsx | same 8-skill kit | (agent-side skills) | same 8-skill kit | android-environment (+ craft-anything plugin) |
| MCP/plugins surface | live ARM64 MCP plugins catalog (`__ow_plugins_catalog.json`) + 1-Tap plugins hub | **17-plugin ARM64 marketplace**, 335-tool reversing doc, Ghostty WASM PTY, local GGUF option | Extensions→Plugins ecosystem + auto-updating ARM64 MCP hub, multi-provider AI hub (75+ providers) | native MCP servers + skills + subagents; plugin marketplace with **live GitHub sync**; GLM-5.4 Max analysis | **Craft Anything** MCP (Ghidra 12.1.4 ARM64: `decompile`/`sleigh`), smart marketplace fusion, multi-agent `bus/` |
| Signature channel | ports 18789/18790 · OAuth `openclaw` · RSA-4096 OTA | 45257/45258 · OAuth `kilo-desktop` · OTA | 45167/45168 · OAuth `opencode` | 45207/45208 · OAuth `zcode` · OTA | 45157/45158 · OAuth `antigravity` |
| minSdk / targetSdk | 28 / 28 | 28 / 28 | 28 / 28 | 28 / 28 | 24 / 28 |
| Distinctives | multi-channel gateway (reach users in existing chat channels), templates + code mode | frontier cloud routing + private on-device models; **16 KB page-size ready**; PKG==10-byte ELF trick documented | leanest footprint (1.0 GB class); Arabic/RTL; SHA-256 runtime manifest phase | pure-black OLED UI; usage analytics; fail-closed approvals | fail-closed `patches/patch_runner.py`; `bus.sh` selftest; 316 SVG UI assets; 12+ locale i18n; `--region-bypass`/`--no-patch` flags (not used by CI) |

## Prompt & skill injection points (how to tailor the agents)

- **System-prompt layer:** each app reads its seed instructions from `core/seed/AGENTS.md` at runtime bootstrap. Editing that file in a vendored tree changes the agent's operating instructions on next install (a "Unified-layer delta" under GOVERNANCE §1 — must be recorded in the per-app guide).
- **Skills layer:** `core/bundled-skills/<skill>/` follow the canonical Agent Skills layout (SKILL.md + resources), the same families governed by APEX-AI-OS `.agents/skills/` — docx/pptx/xlsx/pdf/pdf-reading are directly parallel to the APEX skills catalog, so playbooks written for APEX skills transfer to the on-device agents.
- **Marketplace/MCP layer:** the ARM64 catalogs (`web/*_plugins_catalog.json`, zcode's live GitHub sync) consume plugin definitions from GitHub repositories — the owner's own repos (e.g., APEX-AI-OS) can be registered per app's marketplace UI.
- **Channel layer (OpenClaw):** the gateway exposes the agent over existing messaging channels; credentials are Keystore-encrypted.

## Offloading contract (Redmi 15C)

The device tier runs chat/UI/approvals/light skills; the cloud tier (GitHub-hosted runners) executes heavy work: APK builds of these five apps (this repo's `build-and-release.yml`), Ghidra headless analysis, Chromium/Blender, toolchain installs, batch agentic runs via APEX-AI-OS workflows. Full playbook: `docs/OFFLOAD-PLAYBOOK.md`; device facts: `DEVICE-PROFILE.md`.
