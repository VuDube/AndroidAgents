<div align="center">

# AndroidAgents

**Unified ARM64 Android AI-Agent fleet — 5 production-grade agent IDEs & gateways, one governed repository.**

Vendored from the original `Yhoanes` repositories at pinned commits, CI-built and released as installable APKs from this repo, and wired for offloading heavy AI workloads to GitHub Actions cloud runners — engineered for the **Xiaomi Redmi 15C (4 GB RAM class)** and every arm64-v8a Android 9+ device.

</div>

---

## What is in this repository

Five complete, zero-Gradle, deterministic-build Android applications, each embedding a full AI agent platform that runs **natively** on ARM64 Android (direct kernel `execve()`, no PRoot, no Termux, no Docker, no root):

| # | App | Package | Version pin | Upstream platform | Local port | Vendored at |
|---|-----|---------|-------------|-------------------|------------|-------------|
| 1 | **OpenClaw** | `com.ow.app` | `v2026.12.1-r1` | [OpenClaw](https://github.com/openclaw/openclaw) — autonomous multi-channel AI gateway | 18789 | [`agents/openclaw-android/`](agents/openclaw-android/) |
| 2 | **Kilo** | `com.kl.ide` | `v1.0.0-r2` | [Kilo Code](https://kilo.ai) — open-source AI coding agent (500+ models) | 45257 | [`agents/kilo-android/`](agents/kilo-android/) |
| 3 | **OpenCode** | `com.oc.ide` | `v2.6.4-r1` | [OpenCode](https://github.com/anomalyco/opencode) — terminal-first AI coding agent | 45167 | [`agents/opencode-android/`](agents/opencode-android/) |
| 4 | **ZCode** | `com.zc.ide` | `v4.2.0-r1` | ZCode agent IDE (MCP execution, skills, subagents, GLM-5.4 Max analysis) | 45207 | [`agents/zcode-android/`](agents/zcode-android/) |
| 5 | **Antigravity** | `com.agy` | `v2.42.0` | [Google Antigravity](https://antigravity.google) — Gemini-powered agentic development platform | 45157 | [`agents/antigravity-android/`](agents/antigravity-android/) |

Every vendored app keeps its own `LICENSE`, `NOTICE`, documentation, build system, seed agent instructions (`core/seed/AGENTS.md`), bundled skills, plugins and web control UI — **committed byte-identical to the pinned upstream commit**, including the large binary payloads (agent cores, bootstrap images, vendored `android.jar`/`r8.jar`). The import is machine-proven, not assumed: `.github/workflows/import-upstream.yml` clones each upstream repo on GitHub-hosted runners, verifies the fetched HEAD equals the pin (fail-closed), commits it here, and records per-file SHA-256 + git blob SHA-1 proofs in [`manifests/vendor-index.json`](manifests/vendor-index.json) and [`manifests/binaries-manifest.json`](manifests/binaries-manifest.json) plus a `.upstream-verified` marker per app. [`tools/bootstrap-binaries.sh`](tools/bootstrap-binaries.sh) remains the fail-closed repair path for any missing or corrupted payload (immutable pinned URLs + SHA-256 verification).

## Download the APKs

All five production APKs are attached to this repository's [**Releases**](../../releases) as raw `.apk` files (direct download, per §15.8 of the APEX Product Brief), together with `SHA256SUMS.txt`, signing notes and release notes.

- Latest release: **https://github.com/VuDube/AndroidAgents/releases/latest**
- Install guide (noob-friendly, with signature verification): [`docs/RELEASES.md`](docs/RELEASES.md)

## Build any app yourself (locally or in the cloud)

```bash
# integrity repair path (no-op when the imported tree is intact; fail-closed SHA-256 verify)
./tools/bootstrap-binaries.sh all

# build one app (zero Gradle — vendored toolchain only)
cd agents/openclaw-android && ./build.sh          # → dist/OpenClaw-v2026.12.1-r1.apk
cd ../kilo-android && python3 build.py            # → dist/Kilo-v1.0.0-r2.apk
cd ../opencode-android && ./build.sh              # → dist/OpenCode-v2.6.4-r1.apk
cd ../zcode-android && ./build.sh                 # → dist/ZCode-v4.2.0-r1.apk
cd ../antigravity-android && ./build.sh           # → dist/agy.apk
```

CI does exactly this: [`import-upstream.yml`](.github/workflows/import-upstream.yml) imports and proves the five trees; [`build-and-release.yml`](.github/workflows/build-and-release.yml) builds all five APKs and publishes them to Releases.

## The five-minute path for total beginners

1. Go to [Releases](../../releases) → download the APK of the app you want.
2. Verify its SHA-256 (guide in [`docs/RELEASES.md`](docs/RELEASES.md)).
3. On your Android device, allow *Install unknown apps* for your file manager, then install.
4. Open the app → follow its first-run onboarding → connect your AI provider API key.
5. Read [`docs/NOOB-QUICKSTART.md`](docs/NOOB-QUICKSTART.md) for each app's superpowers and safe defaults.

## Device strategy — Xiaomi Redmi 15C

`DEVICE-PROFILE.md` carries the verified public specification (Helio G81-Ultra, arm64-v8a, Android 15 / HyperOS 2, 4–16 GB RAM classes) plus the Phase-0 device-discovery checklist required by the APEX Product Brief §14.1. `docs/OFFLOAD-PLAYBOOK.md` is the operating strategy: run the lightweight agent clients on-device, and offload heavy workloads (Ghidra analysis, Chromium, toolchain builds, batch agentic runs) to GitHub Actions cloud runners — the on-device apps never require a local LLM, root, Termux or Docker.

## Repository map

```
AndroidAgents/
├── agents/                      # the 5 vendored apps (byte-identical source trees)
├── manifests/                   # upstream pins, integrity manifests, app manifests, scan allowlist
├── tools/                       # bootstrap + verify + scan + import-manifest generators (fail-closed)
├── docs/                        # forensic audit, noob quickstart, offload playbook, release guide, per-app guides
├── signing/                     # signing-model documentation (no key material ever committed)
├── .github/workflows/           # import-upstream → build-and-release → unified-validation → signing-bootstrap
├── DEVICE-PROFILE.md            # Xiaomi Redmi 15C verified profile + discovery gate
├── MASTER-STRATEGY.md           # the unified master development strategy (this repo's plan of record)
├── GOVERNANCE.md                # binding engineering rules (derived from APEX-AI-OS AGENTS.md)
├── ATTRIBUTION.md               # mandatory attribution & license compliance (BY-NC terms honored)
└── SECURITY.md                  # security model, scan evidence, signing model, incident policy
```

## Governance and provenance

- **Upstream pins** — every vendored tree records the exact upstream commit SHA in [`manifests/upstream-pins.json`](manifests/upstream-pins.json). Verification: `./tools/verify-tree.sh`.
- **Attribution** — the upstream works are licensed Apache-2.0 with a mandatory **BY-NC overlay** (attribution + non-commercial). This repository is non-commercial, preserves every upstream `LICENSE`/`NOTICE` unmodified and credits **Yhoanes** prominently — see [`ATTRIBUTION.md`](ATTRIBUTION.md).
- **CI/CD** — minimal-token permissions, actions pinned by full commit SHA, paths filters, concurrency cancellation, step timeouts (APEX Product Brief §16.4).
- **Signing** — no keystore is ever committed. CI builds are debug-signed evaluation builds (installable, honestly labelled); a one-time authorized bootstrap stores persistent per-app signing identities as encrypted GitHub Actions secrets (§15.5).

## Credits

The five applications are created and engineered by **[Yhoanes](https://github.com/Yhoanes)** — original repositories: [openclaw-android](https://github.com/Yhoanes/openclaw-android) · [kilo-android](https://github.com/Yhoanes/kilo-android) · [opencode-android](https://github.com/Yhoanes/opencode-android) · [zcode-android](https://github.com/Yhoanes/zcode-android) · [antigravity-android](https://github.com/Yhoanes/antigravity-android). This unified repository vendors them at pinned commits and adds integration, CI/CD and device-strategy layers; all upstream license terms apply.
