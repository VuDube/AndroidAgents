# Antigravity for Android — Integration Guide

**Identity:** `com.agy` (prod) / `com.agy.dev` (dev) · release pin `v2.42.0` (2026-12-18; `CORE_VERSION 2.42.0` in `config/app.env`; versionCode derived by the build pipeline) · ports 45157/45158 · OAuth scheme `antigravity` · **minSdk 24** (Android 7+) · vendored at `138764e0…`.

**What it is:** **Google Antigravity** — Google's Gemini-powered agentic development platform (editor + terminal + browser agents that plan, execute and verify autonomously) packaged as a native ARM64 Android port by Yhoanes: multi-agent workspaces with parallel subagents, real-time bidirectional voice chat, native ARM64 reverse engineering (**Craft Anything + Ghidra 12.1.4**), smart Android marketplace fusion, execution policies, native Rust `agy-box` engine, hardware diagnostics.

## Architecture (verified in tree)

- `core/language_server.tar.xz` (88 MB) + `core/glibc/` userspace (`libc.so.6`, `libm.so.6`) — the heaviest core of the fleet.
- `plugins/craft-anything/` — MCP server with ARM64 binaries: `craft-anything-cli` (26 MB), `ghidra-arm64/decompile` + `sleigh` — genuine on-device reverse engineering.
- `patches/patch_runner.py` — **fail-closed** staging patcher applied to the pristine core before packaging (skippable upstream with `--no-patch`; CI uses the standard patched release path only).
- `bus/` — message-bus subsystem (`bus.sh`, cmd/lib/modules/profiles/selftest) for multi-agent coordination.
- `skills/android-environment` + 316 SVG UI assets + `web/` (built via `web/build.sh`, byte-for-byte invariant) + i18n catalogs (12+ locales).
- `env/overlay/bin/agy-box` Rust multicall engine; `docs/assets/` carries the walkthrough screenshots.

## Use cases it is best at

Serious agentic engineering sessions; parallel subagent fleets; reverse engineering (Ghidra headless — **8 GB+ RAM class: offload to cloud per `OFFLOAD-PLAYBOOK.md`**); voice-driven agent control; hardware diagnostics dashboards.

## APEX integration

- `antigravity` OAuth bridges device agents to the owner's GitHub repositories; multi-agent `bus` coordination pairs naturally with APEX-AI-OS orchestration patterns (agents/roles/teams).
- Upstream acknowledges Google Antigravity as the underlying platform; Google trademarks and pristine Google payloads remain Google LLC property (see `ATTRIBUTION.md`).

## Build & release (this repo)

CI: `tools/bootstrap-binaries.sh antigravity-android` → `./build.sh` → `dist/agy.apk`; signing via generic `KEYSTORE/KEY_ALIAS/STORE_PASS/KEY_PASS` overrides; the `--region-bypass` and `--no-patch` upstream flags exist but are **not used** by this repository's CI (standard release variant only). Security note: the pristine Google web bundle ships Google's public-by-design feedback key (`web/main.js`) — documented and hash-allowlisted in `manifests/scan-allowlist.json` and `SECURITY.md`.

**Unified-layer deltas: none.** Byte-identical vendoring; binaries pinned fail-closed.
