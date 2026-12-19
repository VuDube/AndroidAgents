# ZCode for Android — Integration Guide

**Identity:** `com.zc.ide` (prod) / `com.zc.dev` (dev) · v4.2.0-r1 (versionCode 4020001) · CORE_VERSION 4.2.0 · ports 45207/45208 · OAuth scheme `zcode` · vendored at `055e6f24…`, release pin `v4.2.0-r1`.

**What it is:** **ZCode** agent IDE — autonomous MCP execution with interactive approval gates, native plugin marketplace (Android ARM64 live GitHub sync), native MCP servers, skills and subagents, plus `glm-5.4 Max` analysis features and a pure-black OLED UI with usage analytics (per upstream README).

## Architecture (verified in tree)

- `core/zcode-core.tar.zst` (60 MB) agent userspace + `env/bootstrap/bootstrap.tar.zst` + `zc-box` Rust multicall box + `libzc_bootstrap.so` Zstd engine + `rg`.
- `core/seed/AGENTS.md` — 27-line seed instructions; `core/bundled-skills/` — the full 8-skill kit (`android-environment`, `docx`, `draft-design-system`, `frontend-design`, `pdf`, `pdf-reading`, `pptx`, `xlsx`).
- `web/` — `__zc_android_boot.js`, `__zc_plugins_catalog.json`, icon.
- Same deliberate constraints as the fleet: `TARGET_SDK=28`, 10-byte package IDs for zero-PRoot ELF prefix rewriting, no root/Termux/Docker.
- Smallest APK of the fleet (~84 MB class per upstream docs).

## Use cases it is best at

Autonomous multi-step tool execution with human approval gates; skill-driven document/web production; subagent delegation; **GLM-5.4 Max model analysis** — notably aligned with the owner's z.ai/GLM ecosystem; plugin marketplace synced live from GitHub.

## APEX integration

- `zcode` OAuth bridges to the owner's GitHub; the marketplace's live GitHub sync can consume the owner's own plugin catalogs (e.g., APEX-AI-OS skill families) subject to upstream plugin format.
- GLM-native analysis makes ZCode the natural on-device front-end for GLM-routed APEX workflows.

## Build & release (this repo)

CI: `tools/bootstrap-binaries.sh zcode-android` → `./build.sh` → `dist/ZCode-v4.2.0-r1.apk`; release signing uses the generic `KEYSTORE/KEY_ALIAS/STORE_PASS/KEY_PASS` overrides (`config/tools.env`); prereqs include zstd/rustc/clang/patchelf (rust bootstrap phase) — all satisfied by GitHub runners.

**Unified-layer deltas: none.** Byte-identical vendoring; binaries pinned fail-closed.
