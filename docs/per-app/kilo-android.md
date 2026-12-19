# Kilo for Android — Integration Guide

**Identity:** `com.kl.ide` (prod) / `com.kl.dev` (dev) · v1.0.0-r2 (versionCode 1000005) · CORE_VERSION 7.8.40 · ports 45257/45258 · OAuth scheme `kilo-desktop` · vendored at `6c7843cd…`, release pin `v1.0.0-r2`.

**What it is:** the **Kilo** open-source AI coding agent platform (kilo.ai — 500+ models, parallel agents, no vendor lock-in) packaged as a native ARM64 Android IDE by Yhoanes: first-launch onboarding with device OAuth, workspace provisioning, multi-pane workbench, frontier cloud routing, private on-device model option, and a **17-plugin ARM64 marketplace** (live 335-tool binary reversing documented upstream).

## Architecture (verified in tree)

- `core/kilo-core.tar.zst` split parts (Kilo core userspace) + `env/bootstrap/bootstrap.tar.zst` + `kl-box` Rust multicall box + `libkl_bootstrap.so` Zstd engine.
- `core/seed/AGENTS.md` — 16-line seed instructions.
- `web/` — workbench UI (`__kl_android_boot.js` class assets).
- **Two engineering facts worth knowing** (from `config/app.env`):
  - PKG and PKG_DEV are exactly **10 ASCII bytes** (`len("com.termux") == 10`) enabling zero-PRoot **in-place ELF prefix rewriting** across glibc, node.elf, dpkg, bash, rg and Bionic shared libs;
  - `TARGET_SDK=28` must stay ≤ 28 so Android 10–16+ allows direct `execve()` from app files dirs without W^X SELinux blocks.
- Upstream declares **16 KB page-size readiness**.

## Use cases it is best at

Coding sessions with multiple parallel agents; model shopping across 500+ providers; privacy-conscious runs with private on-device models **only on 8 GB+ class hardware** (on a Redmi 15C keep models in the cloud tier per `OFFLOAD-PLAYBOOK.md`).

## APEX integration

- `kilo-desktop` OAuth bridges the device IDE to the owner's GitHub; target `VuDube/APEX-AI-OS` for repository-backed tasks and let cloud Actions run the heavy builds.

## Build & release (this repo)

CI: `tools/bootstrap-binaries.sh kilo-android` → `python3 build.py` (the only app with a Python orchestrator; 520 lines, deterministic). **build.py refuses to sign a release build with a debug key** — release signing env `KL_RELEASE_KEYSTORE(+ALIAS/STORE_PASS/KEY_PASS)`; CI's evaluation mode generates an ephemeral keystore so the production package ID still ships, clearly labelled.

**Unified-layer deltas: none.** Byte-identical vendoring; binaries pinned fail-closed.
