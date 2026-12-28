# OPENCODE-STANDALONE-MASTER-STRATEGY.md — Guaranteed Standalone Operation of OpenCode for Android (No Desktop, No QR Pairing)

**Status:** Plan-of-record companion to `docs/per-app/opencode-android.md`, `docs/AGENT-RUNTIME-DETAILS.md` and `docs/OFFLOAD-PLAYBOOK.md`.
**Objective:** guarantee **full functionality and best/fast performance** of the OpenCode APK (`com.oc.ide` / `com.oc.dev`, engine **opencode v2.6.4**, `opencode serve --service` on `127.0.0.1:45167`) **with the desktop and the QR/link pairing flow removed from the critical path entirely** — engineered against current upstream docs (December 2026) and the vendored tree pinned at `6a44479`.

---

## 1. The problem, stated precisely

The upstream OpenCode mobile product is, by design, a **remote for a desktop instance**:

- Official docs: *"OpenCode Mobile is a remote for OpenCode on your computer"* (opencode.ai/mobile). Pairing = `opencode pair` / TUI `/pair` / Desktop → Settings → Pairing, which prints a **one-time link + QR code** (expires after 5 minutes, single use); the phone then connects **through OpenTunnel (`--remote`) or the local network** (getopencode.app/docs/remote-access, /connections, /guides/local-network; opencode.ai/docs/cli/web).
- Following those upstream instructions on the phone creates exactly the experience the owner reported: the app appears to *require* a desktop to scan/paste a QR or link — which defeats the purpose of a native Android APK.

**Decisive fact from the vendored tree (evidence, not assumption):** the Yhoanes Android port does **not** use that desktop pairing model at all. Its pairing is the app pairing **with its own embedded server, entirely on the phone**:

> `CoreProcessSupervisor + CoreReadyProbe: Launches opencode serve --service --hostname 127.0.0.1 --port 45167, polls GET /api/info with HTTP Basic Auth (opencode:<csrfToken>), warms and registers the default workspace … then calls POST /api/pair ({"name":"OpenCode Android"}) + GET /auth/connect/:code to mint a 30-day opencode_session_45167 cookie token.` — `agents/opencode-android/docs/ARCHITECTURE.md` §2, step 4 (pinned upstream tree, byte-identical import).

`OnboardingSeeder` writes `$HOME/.config/opencode/service-stable.json` = `{"hostname":"127.0.0.1","port":45167,"password":"<csrfToken>"}` — **the connection profile is local by construction**. No hostname of any desktop exists in the standalone path. The "QR" the owner saw is therefore one of (a) upstream mobile-app docs/habits, (b) the optional *Connection → Add connection → Scan QR* surface (used to attach the UI to a **remote** server — never required by this APK), or (c) upstream `opencode pair` output followed from upstream docs. None of these is part of the standalone startup chain of this APK.

**Conclusion:** standalone operation is the APK's native, already-implemented mode. The strategy below (i) proves it end-to-end with a verification gate, (ii) removes every residual desktop-shaped step from onboarding (model/provider onboarding), (iii) makes the QR path explicitly optional and inverts it when used, and (iv) guarantees performance through the free-cloud offload tier.

---

## 2. Architecture truth table (what runs where)

| Concern | Where it runs | Evidence |
|---|---|---|
| OpenCode engine (v2.6.4, Pure Bionic ARM64 single binary) | **on-device**, `files/runtime/bin/opencode`, direct `execve()` (targetSdk 28 keeps the W^X-free path) | ARCHITECTURE.md §1 |
| Workbench UI (SolidJS HTML/DOM, native DPR, RTL/Arabic IME) | on-device WebView against `http://127.0.0.1:45167/` with 30-day session cookie | ARCHITECTURE.md §2 step 5 |
| Pairing | **app ↔ own local server** (`POST /api/pair`, cookie `opencode_session_45167`) | ARCHITECTURE.md §2 step 4 |
| Agent workspaces | on-device storage (`/storage/emulated/0/Documents/OpenCode`) | ARCHITECTURE.md §2 step 3 |
| PTY/terminals | on-device `opencode-pty` Protocol v9 (2 MiB ring replay) | README feature table |
| MCP servers | local native ARM64 hub + optional remote MCP | README ("pooled local & remote MCP servers") |
| Model inference | **cloud providers** (never on the 4 GB phone) | §3 below + OFFLOAD-PLAYBOOK |
| Desktop | **not present in any critical path** | this document |

---

## 3. Pillar A — Zero-desktop model provisioning (the real onboarding)

A coding agent is only functional once a model provider is configured. Upstream's habits (`opencode auth login` at a desktop terminal) are the last disguised desktop dependency. On this APK everything needed exists **on the phone**:

1. **75+ providers via the built-in catalog** — OpenCode ships the **models.dev** provider/model catalog; Settings → Providers/Models connects an account or adds a custom provider (opencode.ai/docs/providers). No terminal, no desktop.
2. **Free-tier provider set** (identical to `docs/OPENCLAW-FREE-CLOUD-MASTER-BRIEF.md` §2; verified Dec 2026): **Cerebras** (1 M tokens/day, fastest), **Groq** (~30 req/min class, fastest latency), **Google AI Studio/Gemini** (largest free context; grounding 1,500 req/day), **OpenRouter** (`:free` models 20 req/min, 50/day → 1,000/day after one-time $10 top-up), **Cloudflare Workers AI** (10,000 Neurons/day), **GitHub Models** (free with per-model limits, key = existing GitHub account), **NVIDIA NIM** (1,000 credits), **OpenCode Zen free models** (rotating `*Free` model IDs over OpenAI-compatible endpoints — the vendor-curated coding gateway, sign up at opencode.ai/auth and paste the key on the phone).
3. **OAuth flows on-device:** the app bridges OAuth through **Chrome Custom Tabs** (`xdg-open` shim, README lifecycle row) — provider "sign in with browser" completes on the phone. Where a provider's OAuth only offers a desktop-shaped loopback redirect, use the provider's **API key** path instead (all §3.2 providers issue plain keys); keys are stored on-device (Android Keystore protection per `docs/AGENT-RUNTIME-DETAILS.md`).
4. **Recommended routing for guaranteed full functionality at $0:** primary coding model = Cerebras or Groq open-weight coding model; fallback = OpenRouter `:free`; long-context = Gemini; quick utility = Cloudflare small Llama; curated coding fallback = Zen free models. Configure **all** of them once — the agent fails over automatically on 429s, which is what "guaranteed" means in practice.

---

## 4. Pillar B — Keep the QR/link path strictly optional (and inverted)

| Scenario | Correct standalone posture |
|---|---|
| Normal use | Nothing to scan, nothing to pair. Launch → splash → local `/api/pair` → workbench. |
| "Scan QR" surfaces in Settings → Server / Connection | Ignore them. They exist for attaching the UI to a **remote** server — not needed by this APK. |
| Multi-device use (genuinely want the phone session on a laptop) | **Invert the direction:** the phone is the host. Publish the phone's server privately (Tailscale — free 3 users/100 devices — or `cloudflared` ARM64 run in the Bionic userspace) and point any browser/desktop OpenCode client at `http://<phone-tailnet-ip>:45167`. No desktop installation, no OpenTunnel subscription, no upstream `opencode pair` needed. |
| Upstream remote-control features (`--remote`, OpenTunnel) | Not required for standalone operation; use only if the owner later wants cloud-relayed access, in which case the phone can still be the host. |

**Rule of record:** the QR/link flow must never appear in this repository's documentation as a setup step. `docs/NOOB-QUICKSTART.md` and `docs/per-app/opencode-android.md` describe the on-device provider setup as the only required onboarding.

---

## 5. Pillar C — Performance guarantees (best/fast, on a 4 GB device)

1. **Leanest footprint in the fleet:** the opencode core is Pure Bionic (no glibc layer) — the fastest cold start and lowest RAM of the five apps; keep it as the daily-driver IDE on the Redmi 15C (`docs/AGENT-RUNTIME-DETAILS.md` distinctives row).
2. **Inference speed:** Cerebras/Groq free tiers deliver thousands of tokens/s — coding latency is network-bound, not phone-bound; the phone only orchestrates.
3. **Heavy tasks off-device:** multi-file refactors on huge repos, full test-suite runs, toolchain installs → GitHub Actions cloud tier (public repo = free unlimited minutes) via the apps' GitHub OAuth bridge; results return through the workspace (git). Placement rules: `docs/OFFLOAD-PLAYBOOK.md` §2.
4. **MCP leverage:** local native ARM64 MCP hub for on-device tools; remote MCP servers allowed by the engine for cloud-side tools.
5. **Lifecycle:** SSE/WebSocket background-resume recovery (`oc:host-resume`) + ForegroundService + WakeLock already handle Android's process death; do not promise unattended overnight runs on the device (OFFLOAD-PLAYBOOK §4).

## 6. Pillar D — Verification gate (proof, not assumption)

Run this once after installing the current release (unified-12 or later; verify SHA-256 per `docs/RELEASES.md`):

1. **Cold start with zero desktop involvement:** install → open → splash → workbench renders on `127.0.0.1:45167` (30-day cookie minted automatically). Pass criterion: workbench visible within the upstream-documented sub-200 ms splash-to-ready class, with **no QR, no link, no desktop** at any point.
2. **Provider onboarding on-device:** Settings → Providers → add Cerebras + OpenRouter keys (typed on the phone). Pass: `/models` lists the free-tier models.
3. **End-to-end agent task:** create a session in `/storage/emulated/0/Documents/OpenCode`, ask the agent to write + run a small script via the PTY. Pass: file created, tool executed, diff shown.
4. **Airplane-mode sanity:** with no network, the UI and local tools still open (engine is local); model calls fail gracefully — proving the desktop was never in the loop.
5. **Record** results in `docs/RELEASES.md` device-acceptance evidence (Redmi 15C Phase-0 gate, DEVICE-PROFILE.md).

## 7. Execution ledger (what was done / what is proposed)

**Done in this repository (no upstream changes):**
- This strategy document (canonical standalone onboarding reference).
- Repo-level release hardening already shipped: `tools/verify_shipped_apk.py` launch gate (unified-12+) guarantees the APK's manifest/dex integrity before any device test.
- `docs/NOOB-QUICKSTART.md` + `docs/per-app/opencode-android.md` remain the on-device setup references (no QR/desktop steps present in the standalone path).

**Proposed follow-ups (ordered, all $0):**
1. Add the §6 verification gate results for the Redmi 15C to `docs/RELEASES.md` after the next on-device acceptance run (owner step, Phase-0 gate).
2. Optional unified-layer convenience (documented upstream-request candidate, NOT a vendored-tree edit): an onboarding card in the workbench that surfaces the free-tier provider list (this document's §3.2) at first run.
3. If multi-device access is ever needed: adopt §4's inverted host model (Tailscale/cloudflared) instead of upstream desktop pairing — write the one-page recipe into `docs/OFFLOAD-PLAYBOOK.md` at that time.

## 8. References (opened during this audit, Dec 2026)

- opencode.ai/mobile ("OpenCode Mobile is a remote for OpenCode on your computer"; QR/link one-time pairing)
- getopencode.app/docs/remote-access · /docs/connections · /docs/guides/local-network (pairing expiry 5 min, single use; Settings → Pairing; `opencode pair`)
- opencode.ai/docs/cli/web (QR scan / paste link connects "the same way"; paired sessions persist)
- opencode.ai/docs/providers (models.dev catalog; connect ChatGPT/Google/Vertex/Copilot/Ollama/custom) · opencode.ai/zen (free model IDs; OpenAI-compatible endpoints; Console migration late Oct 2026)
- Vendored evidence: `agents/opencode-android/docs/ARCHITECTURE.md` §1–§3; `agents/opencode-android/README.md` (75+ providers, Custom-Tabs OAuth, PTY v9); `agents/opencode-android/config/app.env` (ports 45167/45168)
- Free-tier provider limits: see `docs/OPENCLAW-FREE-CLOUD-MASTER-BRIEF.md` §10 (same verified snapshot, Dec 2026)
