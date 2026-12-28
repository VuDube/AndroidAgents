# Forensic Audit — Five Upstream Repositories

**Audit date:** 2026-12-19 · **Method:** full clone at HEAD, complete file-tree inventory (git ls-files), binary classification (null-byte + UTF-8 strictness), content analysis of build systems, manifests, seed agent instructions, licenses, releases (authenticated API), and pattern-based credential scanning. **Clones verified:** `git rev-parse` HEAD per repo (pins below). **This audit is the factual basis of `MASTER-STRATEGY.md`.**

## 1. Upstream pins (immutable evidence)

| Repository | Pinned commit (HEAD of main at audit) | Files | Total size | Binaries | Latest release |
|---|---|---|---|---|---|
| Yhoanes/openclaw-android | `f38ada5d20af8ba2f20839171ed98ef5f1a17e12` | 497 | 234.84 MB | 37 | v2026.12.1-r1 (2026-12-03) |
| Yhoanes/kilo-android | `6c7843cd854490b6e09846a42210ad5b1f3eb467` | 484 | 200.98 MB | 41 | v1.0.0-r2 (2026-12-06) |
| Yhoanes/opencode-android | `6a444793ca53c2a8a80866e608360b7d56cbd707` | 257 | 160.28 MB | 33 | v2.6.4-r1 (2026-12-18) |
| Yhoanes/zcode-android | `055e6f2498827617aea1030f6b5d5af876d6692d` | 502 | 135.14 MB | 38 | v4.2.0-r1 (2026-12-09) |
| Yhoanes/antigravity-android | `138764e0d968ab8ca10181bb1ffd2dc82055807f` | 801 | 237.70 MB | 55 | v2.42.0 (2026-12-18) |

Totals: 2,541 tracked files, ~968.9 MB, 204 binary payloads, **0 GitHub Actions workflows in any upstream repo** (only `.github/FUNDING.yml` where present).

## 2. Shared architecture (verified across all five)

- **Native host app:** 100–126 Java sources under `app/src/main/java/<pkg>/{bridge,core,install,net,oauth,…}`; WebView control UI hardened per upstream docs; package IDs `com.ow.app` / `com.kl.ide` / `com.oc.ide` / `com.zc.ide` / `com.agy` (+ `.dev` side-by-side variants).
- **Embedded agent userspace:** large compressed cores executed natively on ARM64 via direct kernel `execve()` — no PRoot, no Termux, no Docker, no root (`TARGET_SDK=28` deliberately preserves the W^X-free execution path; documented in `config/app.env`).
  - OpenClaw: Node v24.22.3 LTS + glibc 2.44 (`core/openclaw-core.tar.zst`, 3 split parts ~166 MB).
  - Kilo: `core/kilo-core.tar.zst` split parts (~125 MB), CORE_VERSION 7.8.40, 17-plugin ARM64 marketplace, 335-tool reversing docs.
  - OpenCode: **Pure Bionic** core (`core/opencode.tar.xz`, 87 MB) — no glibc, no binary patches.
  - ZCode: `core/zcode-core.tar.zst` (60 MB) + native MCP servers, skills, subagents, GLM-5.4 Max analysis.
  - Antigravity: `core/language_server.tar.xz` (88 MB) + glibc userspace + fail-closed `patches/patch_runner.py` + `plugins/craft-anything` (Ghidra 12.1.4 ARM64 MCP) + `bus/` message-bus subsystem.
- **Rust bootstrap engines:** native multicall boxes (`ow-box`, `kl-box`, `agy-box`, `zc-box`) + `lib*_bootstrap.so` Zstd extraction engines (`env/rust`, `tools/rust-bootstrap/prebuilt/arm64-v8a/`).
- **Bundled skills:** `android-environment`, `docx`, `draft-design-system`, `frontend-design`, `pdf`, `pdf-reading`, `pptx`, `xlsx` (in `core/bundled-skills/`; per-app variance recorded in `manifests/apps.json`).
- **Seed agent instructions:** `core/seed/AGENTS.md` per app (16–164 lines) — the agent's initial operating instructions.
- **Zero-Gradle deterministic build:** `build.sh` (or `build.py` for Kilo) sourcing `build/lib/{log,flags,paths,prereqs}.sh` + `build/phases/*.sh` in lexical order (00-dev → 09b-verify), vendored `tools/android.jar` + `tools/r8.jar`, output to `dist/`.
- **CI in upstream: none.** This repository introduces the entire CI/CD layer; upstream trees are unmodified.

## 3. Build pipeline facts (per app)

| Fact | openclaw | kilo | opencode | zcode | antigravity |
|---|---|---|---|---|---|
| Entrypoint | `./build.sh` | `python3 build.py` | `./build.sh` | `./build.sh` | `./build.sh` |
| javac target | `--release 17` | build.py pipeline | phases | phases | phases |
| Host tools (prereqs.sh) | aapt javac java zipalign apksigner zip unzip python3 sha256sum zstd rustc clang patchelf file | build.py checks | aapt javac java zipalign apksigner zip unzip python3 sha256sum gzip file | same as openclaw | same as opencode |
| Release signing env | `OW_RELEASE_KEYSTORE(+ALIAS/STORE_PASS/KEY_PASS)` | `KL_RELEASE_KEYSTORE(+…)`, refuses debug-signed release | `OC_RELEASE_KEYSTORE(+…)` | generic `KEYSTORE/KEY_ALIAS/STORE_PASS/KEY_PASS` | generic `KEYSTORE/KEY_ALIAS/…` |
| Fallback | auto-gen debug keystore | refuses release without key (dev variant instead) | auto-gen debug keystore | auto-gen debug keystore | auto-gen local keystore |
| Signature schemes enforced | v1+v2+v3 (09b-verify) | per build.py | v1+v2+v3 | v1+v2+v3 | v1+v2+v3 |
| Special | RSA-4096 OTA catalog | PKG len == len("com.termux") == 10 → in-place ELF prefix rewriting; 16 KB page-ready claim | Pure Bionic | OLED UI, live GitHub plugin sync | `--region-bypass`/`--no-patch` flags exist upstream (CI builds standard variant only) |

## 4. Security scan results

Pattern set: `github_pat_`, `ghp_`, `gho_`, `sk-ant-`, generic `sk-`, AWS `AKIA…`, Slack `xox…`, Google `AIzaSy…`, PEM private-key blocks — applied to the full trees.

- **openclaw-android: clean.**
- **kilo-android: clean.**
- **opencode-android: clean.**
- **zcode-android: clean.**
- **antigravity-android: one finding** — Google's *public-by-design* web feedback API key in `web/main.js` (pristine Google web bundle content, shipped inside Google's own products; an identifier, not a secret; server-side restricted). Allowlisted by exact path + file SHA-256 `76346c3a9a8e92521f3738a1077832e60670cd825267996ab03dfa8ea2bd451a` in `manifests/scan-allowlist.json`; any change to the file voids the entry and fails CI.

## 5. License review (redistribution compliance)

All five: **Apache-2.0 base (Part II) + mandatory BY-NC overlay (Part I)** — attribution (retain LICENSE+NOTICE, prominent credit, visible repo link) + strict non-commercial restriction; conflict resolves in favor of Part I. antigravity-android's Part I header is labeled "DERIVATIVE" (terms substantively equivalent: attribution + non-commercial for the derived Android host). NOTICE files present in all five and preserved unmodified. This repository is non-commercial and satisfies §2(a)-(c) of each license — see `ATTRIBUTION.md`.

## 6. Device compatibility review

All five: `arm64-v8a` only, 4 GB RAM minimum, minSdk 28 (Antigravity minSdk 24), targetSdk 28 everywhere. Xiaomi Redmi 15C (Helio G81-Ultra, Android 15/HyperOS 2, arm64-v8a) meets every floor; heavy features (Ghidra headless, Chromium, Blender, local GGUF models, toolchains) require 8 GB+ class resources per upstream docs → cloud offload mandatory on this device (see `docs/OFFLOAD-PLAYBOOK.md`).

## 7. Defects, limitations and risks observed upstream

1. **No CI anywhere** — releases were built manually by the author; no reproducibility evidence. *Mitigated here by the full CI/CD layer.*
2. **~970 MB of binaries in git** — slow clones, no integrity manifest upstream. *Mitigated here by pinned binary manifests + fail-closed restore.*
3. **Release-signing keystores are external to the repos** — upstream APKs cannot be rebuilt bit-identically. *Mitigated here by the §15.5 bootstrap model (persistent CI identities).*
4. **Kilo `build.py` refuses release builds without a configured key** — correct fail-closed behavior; CI handles the evaluation path explicitly.
5. **16 KB page-size readiness**: claimed for Kilo; JNI libs (`lib*_bootstrap.so`, `libzstd.so`) of the others are 4 KB-era builds. Redmi 15C (Helio G81 class) uses 4 KB pages — no impact on the target device; verify on any 16 KB-page device before claiming support.
6. **antigravity `--region-bypass` flag** exists upstream — *not* used by this repo's CI (standard variant only).
7. **Kilo `build.py --dev` ships unlaunchable APKs** (found by shipped-artifact forensics, 2026-12-28): dev mode rewrites only the manifest text + core/env payload prefixes, leaving ~100 Java sources under `com.kl.ide.*`; the resulting APK declares six `com.kl.dev.*` components absent from `classes.dex` -> `ClassNotFoundException` at every launch, on every device. *Mitigated here by `tools/fix_kilo_dev_package.py` (CI working-tree patch) + the universal `tools/verify_shipped_apk.py` launch gate; fixed release: unified-12.*
8. **Kilo `AndroidManifest.xml` hardcodes stale version attributes** (`versionCode=1000001`/`versionName=1.0.0-r1` vs `app.env` `1000005`/`1.0.0-r2`), and classic `aapt package` ignores `--version-code/--version-name` for attributes already present - upstream's own prod APK v1.0.0-r2 ships the stale values. *Mitigated here by manifest version normalization in `tools/fix_kilo_dev_package.py`.*
9. Upstream `web/` bundles contain minified third-party UI code — reviewed only at scan level here; treat as opaque upstream payloads pinned by hash.

## 8. Modern best-practice benchmark (why the unified layer exists)

| Practice | Upstream state | This repository |
|---|---|---|
| Reproducible CI builds | none | 4 workflows, SHA-pinned actions, minimal tokens |
| Release provenance | none published | pins + SHA256SUMS + fingerprints + verify reports |
| Secret governance | external keystores | §15.5 bootstrap + VAULT-strict scan |
| Dynamic path-scoped builds | n/a | matrix from changed paths |
| Concurrency + timeouts | n/a | every workflow |
| Attribution compliance | satisfied by upstream files | preserved verbatim + ATTRIBUTION.md |
| Device policy | README guidance | DEVICE-PROFILE + OFFLOAD-PLAYBOOK (§14.2) |
