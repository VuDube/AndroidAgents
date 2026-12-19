# OpenClaw for Android — Integration Guide

**Identity:** `com.ow.app` (prod) / `com.ow.dev` (dev) · v2026.12.1-r1 (versionCode 202612011) · ports 18789/18790 · OAuth scheme `openclaw` · vendored at upstream commit `f38ada5d…`, release pin `v2026.12.1-r1`.

**What it is:** standalone **OpenClaw (v2026.12.1)** — the open-source autonomous multi-channel AI gateway (OpenClaw Foundation / Peter Steinberger; formerly Clawdbot/Moltbot) — packaged as a native ARM64 Android host: gateway, control UI, agents, skills, templates and Code Mode in one APK. Engineered by Yhoanes.

## Architecture (verified in tree)

- `core/openclaw-core.tar.zst` — Node v24.22.3 LTS + glibc 2.44 userspace (3 split parts), extracted on first launch and executed natively (direct `execve()`, zero PRoot).
- `core/tools/` — `openclaw` launcher, `node`, chrome/open helpers, Shizuku `rish` tooling (optional `uid=2000(shell)`).
- `core/seed/AGENTS.md` — 19-line seed agent instructions injected into the runtime.
- `core/bundled-skills/` — `android-environment`, `docx`, `draft-design-system`, `frontend-design`, `pdf`, `pdf-reading`, `pptx`, `xlsx`.
- `web/` — hardened WebView control UI (`__ow_android_boot.js`, live ARM64 MCP plugins catalog `__ow_plugins_catalog.json`).
- `env/` — bootstrap (Bionic/glibc userspace image), `ow-box` Rust multicall box, `rg`, `libow_bootstrap.so` Zstd engine, DNS overlay (`libow_go_dns`).
- Native: Android Keystore **AES-256-GCM** credential storage; RSA-4096 v1+v2+v3 signed APK; live ARM64 MCP catalog; **RSA-4096 GitHub-Releases OTA**.

## Use cases it is best at

Always-on personal agent reachable through your existing channels (Discord/iMessage/Slack/Teams-class gateways per upstream docs), document skills, code mode edits, template-driven work. 4 GB RAM minimum; 8 GB+ recommended for Ghidra/Blender/Chromium-class add-ons (offload those — `OFFLOAD-PLAYBOOK.md`).

## APEX integration

- The app's GitHub OAuth bridge connects to the owner's repositories — point it at `VuDube/APEX-AI-OS` to let the on-device agent execute repository-backed tasks.
- Skills families match APEX-AI-OS `.agents/skills` governance (same canonical structure).
- Heavy jobs → APEX workflows on GitHub runners; device consumes results via git sync.

## Build & release (this repo)

CI: `tools/bootstrap-binaries.sh openclaw-android` → `./build.sh` → `dist/OpenClaw-v2026.12.1-r1.apk`; release signing env `OW_RELEASE_KEYSTORE(+ALIAS/STORE_PASS/KEY_PASS)`; upstream verify phase enforces v1+v2+v3 signatures, required APK entries (`assets/runtime/bin/{node,openclaw,openclaw-host,rish,…}`, `assets/core-archive/openclaw-core.tar.zst`, bootstrap + overlay binaries) and payload integrity (Zstd magic + gzip checks).

**Unified-layer deltas: none.** The vendored tree is byte-identical to the pinned upstream commit; binaries are pinned in `manifests/binaries-manifest.json` and restored fail-closed at build time.
