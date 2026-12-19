# OpenCode for Android — Integration Guide

**Identity:** `com.oc.ide` (prod) / `com.oc.dev` (dev) · v2.6.4-r1 (versionCode 2060401) · CORE_VERSION 2.6.4 · ports 45167/45168 · OAuth scheme `opencode` · vendored at `6a444793…`, release pin `v2.6.4-r1`.

**What it is:** **OpenCode** — the open-source terminal-first AI coding agent (75+ providers; SST lineage, now anomalyco) packaged as a native ARM64 Android IDE by Yhoanes: native Extensions→Plugins ecosystem, multi-provider AI hub, adaptive mobile/tablet UX, complete settings control with experimental features.

## Architecture (verified in tree)

- **Pure Bionic core** — `core/opencode.tar.xz` (87 MB) runs against Android's own Bionic libc: **no glibc, no binary patches** (the leanest of the five ports), plus `core/tools/opencode-pty` for terminal sessions.
- `env/overlay/bin/oc-box` (Rust multicall box) + `rg` + `libpcre2-8.so`; `env/bootstrap/bootstrap.tar.gz` Bionic userspace.
- `web/` — `__oc_android_boot.js`, MCP catalog, icon.
- Build phases include a SHA-256 **runtime integrity manifest** (`assets/runtime/manifest.json`) and an ELF-Bionic + gzip verification stage (09b).
- Lightest host toolchain of the five: no zstd/rustc/clang/patchelf requirement.

## Use cases it is best at

Fast terminal-style coding on modest hardware; the smallest RAM/storage footprint of the fleet (1.0 GB class) — **the best first app for a Redmi 15C**; provider-hopping across many AI vendors from one UI.

## APEX integration

- `opencode` OAuth scheme connects the device agent to the owner's GitHub repositories; pair with APEX-AI-OS workflows for cloud execution of heavy tasks.

## Build & release (this repo)

CI: `tools/bootstrap-binaries.sh opencode-android` → `./build.sh` → `dist/OpenCode-v2.6.4-r1.apk`; release signing env `OC_RELEASE_KEYSTORE(+ALIAS/STORE_PASS/KEY_PASS)`; verify phase enforces signatures + Bionic ELF integrity.

**Unified-layer deltas: none.** Byte-identical vendoring; binaries pinned fail-closed.
