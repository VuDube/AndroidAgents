# STATUS — delivery phases

| Phase | State | Content |
|---|---|---|
| **Phase 1 — governance & provenance layer** | **LIVE** | README, MASTER-STRATEGY, GOVERNANCE, SECURITY, ATTRIBUTION, DEVICE-PROFILE, full docs set, upstream pins, apps manifests, scan allowlist, fail-closed tools (`bootstrap-binaries.sh`, `verify-tree.sh`, `secret-scan.py`) |
| **Phase 2 — source import + CI activation** | pending one credential | atomic push of the 5 vendored trees (2,337 text files, byte-identical, pre-verified by blob SHA-1), the two generated manifests (`binaries-manifest.json` — 204 pinned binaries, `vendor-index.json` — 2,337 file hashes), and the 4 schema-validated CI workflows; the final commit message carries the `[release]` marker → CI restores pinned binaries, builds all five apps, and publishes the first unified Release with raw APKs |

Why Phase 2 is atomic: the MCP/API transport used for Phase 1 cannot carry 2,337 files (~63 MB) — an authenticated git push is required. The repository never passes through a half-vendored state: `tools/verify-tree.sh` passes only in the documented PENDING-VENDOR state (governance live, sources absent) and fails closed on any inconsistent combination.

No mock content, no placeholder workflows, no red CI runs are shipped in any phase.
