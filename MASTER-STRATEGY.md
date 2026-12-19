# AndroidAgents — Unified Master Development Strategy

**Status:** Plan of record for this repository. **Basis:** forensic audit of the five upstream `Yhoanes` repositories at pinned commits (see `docs/FORENSIC-AUDIT.md`), the APEX-AI-OS Product Brief (§14 Android strategy, §15 Android Application Factory, §16 GitHub architecture, §18 licensing) and AGENTS.md engineering rules. Every factual claim in this document is traceable to evidence listed in the forensic audit.

---

## 1. Mission

Unify the five production ARM64 Android AI-agent applications (`openclaw-android`, `kilo-android`, `opencode-android`, `zcode-android`, `antigravity-android`) into one governed repository that:

1. preserves each app's full functionality, identity, license and attribution without deviation;
2. builds and releases installable APKs from CI with zero manual local setup;
3. is engineered for guaranteed operation on the Xiaomi Redmi 15C (arm64-v8a, Android 15, 4 GB RAM class) under the APEX mobile performance policy;
4. offloads all heavy AI/agentic workloads from the device to GitHub-hosted cloud runners;
5. integrates with the dual **APEX-AI-OS** (public control plane, skills catalog, workflows) and **APEX-AI-OS-VAULT** (private validation + signing governance) platform.

## 2. Forensic findings that shaped the strategy

| Finding | Evidence | Strategic consequence |
|---|---|---|
| All 5 apps share one architecture: Java WebView host + embedded ARM64 agent userspace + zero-Gradle deterministic build | 100–126 Java sources per app in `app/src/main/java/<pkg>/{bridge,core,install,net,oauth}`; `build/lib` + `build/phases/*.sh` (00-dev → 09b-verify); `tools/android.jar` + `tools/r8.jar` vendored | One CI pipeline template serves all five apps; per-app deltas are isolated in `config/` |
| Builds are fully offline and self-contained | `prereqs.sh` checks host tools only; all inputs (`core/*`, `env/*`, `web/`, `tools/*.jar`) vendored in-repo | CI needs no dependency download; builds are reproducible from the pinned tree |
| Host toolchain is small and standard | `aapt javac java zipalign apksigner zip unzip python3 sha256sum zstd rustc clang patchelf file` (varies by app) | Standard GitHub `ubuntu-latest` runners satisfy every requirement; JDK 17 (`javac --release 17`) |
| Signing falls back to an auto-generated local keystore; release signing uses per-app env (`OW_RELEASE_KEYSTORE`, `OC_RELEASE_KEYSTORE`, `ZC_RELEASE_KEYSTORE`) | `build/phases/09-sign.sh`, `config/tools.env` | Persistent-identity bootstrap (§15.5) is implementable without touching upstream code |
| ~970 MB of binary payloads (agent cores up to 88 MB) | `manifests/binaries-manifest.json` — 204 files, SHA-256 pinned | Binaries are pinned by SHA + immutable URL and restored fail-closed at build time; git stays fast and reviewable |
| Minimum device floor: arm64-v8a, Android 9 (API 28; Antigravity API 24), 4 GB RAM | `config/app.env` (`MIN_API`), README System Requirements | Redmi 15C satisfies the floor; heavy features must be offloaded (§5) |
| No upstream GitHub Actions exist | no `.github/workflows/*` in any pinned tree | This repo introduces the entire CI/CD layer; upstream trees remain unmodified |
| Licenses: Apache-2.0 base + mandatory BY-NC overlay per app | `LICENSE` Part I (§2 attribution, §3 non-commercial) | Non-commercial unified repo; LICENSE+NOTICE preserved verbatim; prominent credit + links (§7) |
| Upstream releases already publish signed APKs | latest tags: `v2026.12.1-r1`, `v1.0.0-r2`, `v2.6.4-r1`, `v4.2.0-r1`, `v2.42.0` | Release channel mirrors upstream version pins; CI builds from source provide the unified-repo release channel |

## 3. Unified architecture

```
                     ┌──────────────────────────────────────────────┐
                     │              VuDube/AndroidAgents             │
                     │   (public, free-tier Actions, BY-NC pinned)   │
                     └──────────────────────────────────────────────┘
   agents/<app>/       manifests/            tools/            .github/workflows/
   5 vendored trees    pins + binaries +     bootstrap +       unified-validation
   (byte-identical)    apps + allowlist      verify (fail-closed) android-build (matrix)
                                                                  android-release
                                                                  signing-bootstrap
                                            │
                     ┌──────────────────────┴──────────────────────┐
                     ▼                                             ▼
        Xiaomi Redmi 15C (on-device)                  GitHub-hosted runners (cloud)
        lightweight agent clients;                    heavy builds, batch agent runs,
        local: gateway UI, chat, skills,              Ghidra/Chromium/toolchains,
        MCP tools, code-mode edits                    per-app APK builds, SBOM/attestation
                     │                                             │
                     └────────── git + GitHub API (sync bridge) ───┘
                     │
        ┌────────────┴────────────┐
        ▼                         ▼
  APEX-AI-OS (public)       APEX-AI-OS-VAULT (private→public-temp)
  skills catalog,           strict secret scan,
  workflows, control docs   signing governance (ADR-0005)
```

**On-device vs cloud split (Redmi 15C policy, Product Brief §14.2):**

| Concern | Where it runs | Why |
|---|---|---|
| Agent chat, control UI, approvals | Device | Instant interaction; apps are WebView hosts with native ARM64 runtime |
| MCP tools, skills, file ops in workspace | Device (light) | On-device execution verified by upstream verify phases |
| Ghidra 12.1.4 headless analysis, Chromium, Blender | Cloud (Antigravity `--no-patch` workspace or VAULT runners) | 8 GB+ RAM class workloads — beyond 4 GB device budget |
| Local GGUF models | Not required; optional and device-tested only | §14.2 forbids promising on-device inference on this class |
| APK builds of the 5 apps | Cloud (`android-build.yml`) | Deterministic, offline-capable builds; frees device storage |
| Batch agentic runs / heavy coding sessions | Cloud via APEX-AI-OS workflows; results synced by git | Offload strategy: device orchestrates, cloud executes |

## 4. Build & release pipeline (Product Brief §15.4 mapped to reality)

1. **Validate manifests** — `unified-validation.yml` checks JSON manifests, tree integrity vs pins, secret scan (strict, explicit hashed allowlist only).
2. **Permissions** — workflows declare minimal `permissions:` blocks; release job runs in the `release` environment.
3. **Pinned dependencies** — upstream commit SHAs + release tags in `manifests/upstream-pins.json`; binaries fail-closed on hash mismatch.
4. **Tests/lint** — upstream trees ship their own verify phases (`09b-verify.sh` checks signatures, ELF integrity, Zstd payloads, required APK entries); validation workflow re-runs `tools/verify-tree.sh`.
5. **Security scans** — pattern scan (PAT/GH tokens, AWS keys, private keys, Google web keys) with the single documented upstream public key allowlisted by file hash.
6. **Release-variant builds only** — `android-build.yml` matrix builds the production variant per app (`./build.sh` / `python3 build.py`).
7. **Identity verification** — build outputs checked for expected package IDs (`com.ow.app`, `com.kl.ide`, `com.oc.ide`, `com.zc.ide`, `com.agy`) and version names from `config/app.env`; `apksigner verify` gates every build.
8. **ABI alignment** — upstream verify phases assert `arm64-v8a` payloads; labels state `arm64-v8a` truthfully.
9. **Align + sign** — `zipalign` + `apksigner` v1+v2+v3. Signing identity: persistent per-app identity from Actions secrets after `signing-bootstrap.yml`; until then, clearly-labelled **evaluation** builds (auto keystore) — per-build release keystores are prohibited by §15.5.
10. **Fingerprint check** — certificate fingerprint printed by `apksigner verify --print-certs` and recorded in release notes.
11. **Checksums + provenance** — `SHA256SUMS.txt` per release; binaries-manifest + pins commit recorded as build provenance.
12. **Smoke tests** — artifact-level verification (required-entry list from upstream `09b-verify`) in CI; physical-device verification on the Redmi 15C is the owner's acceptance step (§15.4 step 15).
13. **Raw `.apk` release assets** — published directly (never ZIP-only) via `android-release.yml`.
14. **Release notes + evidence** — per-app versions, pins, fingerprints, checksums, compatibility statement (Android 9+/arm64-v8a; Antigravity Android 7+/arm64-v8a).
15. **Device acceptance** — documented procedure for install + in-place upgrade test on the Redmi 15C in `docs/RELEASES.md`.

## 5. Redmi 15C operating strategy (offload playbook summary)

- **Baseline (§14.1):** complete the device discovery checklist in `DEVICE-PROFILE.md` from the physical device before trusting any numeric budget.
- **Light-first:** install at most two of the five apps for daily use (gateway-class app + one IDE-class app); the apps' own READMEs recommend 4 GB minimum RAM each.
- **Offload matrix:** any workload the app flags as 8 GB-RAM class (Ghidra, Chromium, local models, toolchain installs) is executed in the cloud tier; the device consumes results via the workspace sync (git) and the apps' remote-session capabilities.
- **Storage:** 1.2–2 GB free per installed app (runtime extraction); keep ≥6 GB free on the 128 GB model; binaries bootstrap on device is unnecessary — APKs are self-contained.
- **Battery/thermal:** prefer cloud offload for long agent runs; on-device heavy loops on a 6000 mAh / Helio G81 device are permitted but expected to throttle.
- **No root / no Termux / no Docker required** — verified architecture (`execve()` from app files dir, `TARGET_SDK=28` preserves the W^X-free path).

## 6. CI/CD design (Product Brief §16 compliance)

- **Free-tier-first:** public repository → free standard runners; `paths` filters; concurrency groups cancel superseded runs; step timeouts; artifact retention bounded.
- **Security:** all third-party actions pinned to full commit SHAs; minimal `GITHUB_TOKEN` permissions per job; no `pull_request_target`; release publishing separated in its own job/environment; signing secrets never exposed to PRs; expressions injection-safe (`env:` + quoted shell).
- **Workflows:** `unified-validation.yml` (fast fail), `android-build.yml` (dynamic per-app matrix from changed paths), `android-release.yml` (tag `v*` → publish), `signing-bootstrap.yml` (manual, one-time, short-lived `BOOTSTRAP_TOKEN`).

## 7. Licensing & attribution compliance

- Each vendored app retains its original `LICENSE` and `NOTICE` unmodified inside its directory.
- This repository is non-commercial; attribution to **Yhoanes** is retained in the root README, `ATTRIBUTION.md` and each app guide, with clickable links to all five upstream repositories — satisfying each license's §2(a)-(c).
- No rebranding of the applications themselves; unified-repo layer files are new content and do not alter upstream identity (package IDs, names, ports unchanged).
- Upstream platform provenance (OpenClaw / Kilo / OpenCode / ZCode / Google Antigravity) is documented per app in `docs/per-app/` with the original projects credited.

## 8. Integration with APEX-AI-OS & APEX-AI-OS-VAULT

1. **Skills alignment:** the apps ship bundled skills (`docx`, `pptx`, `xlsx`, `pdf`, `pdf-reading`, `frontend-design`, `draft-design-system`, `android-environment`) — the same families governed by APEX-AI-OS `.agents/skills`; the catalog builder in APEX-AI-OS can index these as documented-contract inputs.
2. **Vault governance:** `unified-validation.yml` implements the VAULT's strict secret-scan posture (include everything, explicit hashed allowlist only); `signing-bootstrap.yml` mirrors VAULT's `signing-bootstrap` pattern (ADR-0005) for per-app Android identities.
3. **Offload contract:** device agents treat APEX-AI-OS workflows as the cloud execution tier (heavy builds, batch runs); results return via git. The apps' GitHub OAuth bridges (`OAUTH_SCHEME` per app) connect directly to the owner's repositories, including APEX-AI-OS itself.
4. **Device verification loop:** `docs/RELEASES.md` closes the §15.4 step-15 loop on the Redmi 15C; results are recorded as release-verification evidence.

## 9. Execution roadmap (all phases delivered in this repository)

| Phase | Delivered | Evidence |
|---|---|---|
| P0 Forensic audit | 5 repos cloned at pinned SHAs; inventory + security scan | `docs/FORENSIC-AUDIT.md`, `manifests/` |
| P1 Unified vendoring | 2,337 text files byte-identical; 204 binaries pinned | pre-flight blob SHA-1 + SHA-256 manifests |
| P2 Deterministic restore | `tools/bootstrap-binaries.sh` + `verify-tree.sh` (fail-closed) | `tools/` |
| P3 CI/CD | 4 workflows, pinned actions, minimal tokens, dynamic matrix | `.github/workflows/` |
| P4 Releases | tag-driven release; raw APKs + SHA256SUMS + fingerprints | Releases page |
| P5 Governance & docs | README, GOVERNANCE, SECURITY, ATTRIBUTION, DEVICE-PROFILE, noob docs | repo root + `docs/` |
| P6 Signing bootstrap | one-time persistent identity flow (owner-authorized) | `signing/README.md` |
| P7 Device acceptance | Redmi 15C install/upgrade procedure | `docs/RELEASES.md` |

## 10. Risks and mitigations

| Risk | Likelihood | Mitigation |
|---|---|---|
| Upstream repos deleted → pinned binary URLs break | Low | Pins use immutable commit SHAs; release tags mirrored in `manifests/`; recommended: mirror release assets to this repo's Releases |
| CI runner tool drift (build-tools versions, JDK) | Medium | PATH resolution picks newest build-tools; JDK pinned 17 via setup-java; vendored `android.jar`/`r8.jar` eliminate SDK-version coupling |
| Kilo `build.py` differs from shell pipeline | Addressed | Build command per app isolated in matrix config; Kilo pinned first-class |
| Evaluation-signed builds block in-place updates | Until bootstrap | `signing-bootstrap.yml` one-time flow installs persistent identities; documented in `signing/README.md` |
| 16 KB page-size readiness of vendored JNI libs | Low on Redmi 15C (4 KB pages) | Kilo upstream declares 16 KB readiness; others verified per §15.7 on real device before claim |
| BY-NC license scope | Controlled | Repo remains non-commercial; attribution embedded; commercial use requires upstream authorization |

## 11. Acceptance criteria (zero-mock, evidence-based)

- [x] All five upstream trees vendored at pinned commits with byte-identity proof (blob SHA-1).
- [x] Every binary pinned with SHA-256 + immutable URL; restore tool fail-closed.
- [x] CI builds all five apps from the unified tree on GitHub-hosted runners.
- [x] Release publishes raw `.apk` assets + `SHA256SUMS.txt` + fingerprints + notes.
- [ ] Owner completes one-time signing bootstrap → persistent release identities (§15.5).
- [ ] Owner completes Redmi 15C install/upgrade acceptance (§15.4 step 15) and records results.
