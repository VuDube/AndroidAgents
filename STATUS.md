# STATUS — delivery phases

| Phase | State | Content |
|---|---|---|
| **Phase 1 — governance & provenance layer** | **LIVE** | README, MASTER-STRATEGY, GOVERNANCE, SECURITY, ATTRIBUTION, DEVICE-PROFILE, full docs set, upstream pins, apps manifests, scan allowlist, fail-closed tools (`bootstrap-binaries.sh`, `verify-tree.sh`, `secret-scan.py`, `generate-import-manifests.py`) |
| **Phase 2 — source import + CI activation** | **AUTOMATED — no credential needed** | `.github/workflows/import-upstream.yml` clones the five upstream repos at their pinned commits on GitHub-hosted runners, verifies each HEAD equals the pin (fail-closed), commits each as `agents/<slug>/` (byte-identical mirror + `.upstream-verified` marker) and generates the integrity manifests (`vendor-index.json`, `binaries-manifest.json`, `import-state.json`). `.github/workflows/build-and-release.yml` chains via `workflow_run`, builds all five APKs (JDK 17 + Android build-tools + per-app Python; Kilo on 3.14 for `compression.zstd`) and publishes them as raw `.apk` assets on a GitHub Release with SHA-256 checksums. `unified-validation.yml` enforces the VAULT-strict scan + pin validation; `signing-bootstrap.yml` provisions persistent release identities (owner one-time). |

Unified-layer additions (documented, minimal): `agents/<slug>/.upstream-verified` integrity markers and the three generated manifests — everything else under `agents/` is byte-identical to upstream.

Import volume facts (audited): 2,541 tracked files, ~1.7 GB, largest single file 83.3 MB — all under GitHub's 100 MB per-file hard limit; import runs on public-repo runners at zero Actions-minute cost.
