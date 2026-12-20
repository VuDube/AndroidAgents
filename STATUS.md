# STATUS — delivery phases

| Phase | State | Content |
|---|---|---|
| **Phase 1 — governance & provenance layer** | **LIVE** | README, MASTER-STRATEGY, GOVERNANCE, SECURITY, ATTRIBUTION, DEVICE-PROFILE, full docs set, upstream pins, apps manifests, scan allowlist, fail-closed tools (`bootstrap-binaries.sh`, `verify-tree.sh`, `secret-scan.py`, `generate-import-manifests.py`) |
| **Phase 2 — source import + CI activation** | **LIVE — executed and verified 2026-12-20** | `.github/workflows/import-upstream.yml` clones the five upstream repos at their pinned commits on GitHub-hosted runners, verifies each HEAD equals the pin (fail-closed), commits each as `agents/<slug>/` (byte-identical mirror + `.upstream-verified` marker) and generates the integrity manifests (`vendor-index.json`, `binaries-manifest.json`, `import-state.json`). `.github/workflows/build-and-release.yml` chains via `workflow_run`, builds all five APKs (JDK 17 + Android build-tools + per-app Python; Kilo on 3.14 for `compression.zstd`) and publishes them as raw `.apk` assets on a GitHub Release with SHA-256 checksums. `unified-validation.yml` enforces the VAULT-strict scan + pin validation; `signing-bootstrap.yml` provisions persistent release identities (owner one-time). |

Unified-layer additions (documented, minimal): `agents/<slug>/.upstream-verified` integrity markers and the three generated manifests — everything else under `agents/` is byte-identical to upstream.

Import volume facts (audited): 2,541 tracked files, ~1.7 GB, largest single file 83.3 MB — all under GitHub's 100 MB per-file hard limit; import runs on public-repo runners at zero Actions-minute cost.


## Executed state (2026-12-20, evidence-verified)

- **CI activated** (owner PAT, blob-verified pushes): `unified-validation` `5d6ba46`, `import-upstream` `1265957`, `build-and-release` `a0e14dc`, `signing-bootstrap` `fde55a1`. `unified-validation` run #1 **GREEN** at `5d6ba46` (tree integrity, VAULT-strict secret scan, pins validation).
- **Import executed** (run `50641281092`, **GREEN**): all five upstream repos admitted at their exact pins — `openclaw-android` `f38ada5d`, `kilo-android` `6c7843cd`, `opencode-android` `6a44479`, `zcode-android` `055e6f2`, `antigravity-android` `138764e0` — each committed as `agents/<slug>/` + `.upstream-verified` marker; `vendor-index.json`, `binaries-manifest.json`, `import-state.json` generated. File totals match the upstream pin trees byte-for-byte (e.g. antigravity 801 blobs + 1 marker = 802).
- **Build + Release executed** (run `50649759347`, **GREEN**, all 6 jobs): five arm64-v8a **dev editions** published as Release [`unified-8`](https://github.com/VuDube/AndroidAgents/releases/tag/unified-8) — `OpenClaw-Dev-v2026.12.1-r1.apk` (184.4 MB), `Kilo-dev-v1.0.0-r2.apk` (142.9 MB), `OpenCode-Dev-v2.6.4-r1.apk` (135.9 MB), `ZCode-Dev-v4.2.0-r1.apk` (82.6 MB), `antigravity-dev.apk` (152.1 MB) — plus `SHA256SUMS.txt`. Checksum integrity independently re-verified by downloading a released APK and matching its SHA-256.
- **CI defects root-caused and fixed en route** (each evidence-based, schema-validated, blob-pinned):
  1. `import-upstream` archived the unborn `HEAD` of the fresh mirror (`not a valid object name: HEAD`) → archive the fetched pin (`3dd1cf5`).
  2. Upstream `build.sh` scripts stored non-executable (100644) → invoke via `bash` (`2643e26`).
  3. Kilo's release signing gate → uniform `--dev` editions with the scripts' own debug-keystore fallbacks, side-by-side installable (`2643e26`).
  4. `qemu-user-static` package gone on ubuntu-latest (26.04) → `qemu-user` (`825ed6a`).
  5. Antigravity's `@raw/agy_core_cert` (cert of the patched core, kept out of upstream git) → CI-injected phase boots the staged core under `qemu-aarch64` with the bundled glibc loader/libs, captures the presented TLS certificate, installs it as `res/raw/agy_core_cert.pem` before aapt; fails closed (`825ed6a`).
  6. OpenClaw core archive (166 MB, kept out of upstream git) → provisioned from the pinned upstream release APK's `assets/core-archive/openclaw-core.tar.zst`; the build phase re-verifies zstd integrity + required entries + ELF64 AArch64 header (`825ed6a`).
  7. OpenCode prereq gate lacks the `.tar.xz` case its stage phase supports → working-tree `tar.xz → tar.gz` conversion, vendored tree untouched (`825ed6a`).
  8. OpenClaw Rust bootstrap compiles with bare host clang/rustc and Termux fallbacks → NDK AArch64-Android cross-compile shims (`--target aarch64-linux-android28`, NDK linker, `rustup target add`), Termux-shaped `PREFIX`, `TMPDIR` (`41c324d`); APK-level arch gate asserts the shipped `libow_bootstrap.so` is `ARM aarch64` (`209a23c`).
- **Vendored-tree invariant holds:** every CI repair works in the runner's working tree only; `agents/` remains byte-identical to upstream + markers (arch gate verified inside the shipped APK, not by patching sources).
- **Pending (owner one-time):** `signing-bootstrap` (protected `signing` environment + short-lived `BOOTSTRAP_TOKEN`) for persistent per-app release identities; until then releases are honest debug-signed dev editions as labelled.
