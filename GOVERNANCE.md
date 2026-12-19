# GOVERNANCE — Binding Engineering Rules

Derived from APEX-AI-OS `AGENTS.md` and the Product Brief §15–§16. These rules bind every change to this repository.

## 1. Non-negotiable rules

1. **Upstream fidelity.** Files under `agents/<app>/` must remain byte-identical to the pinned upstream commit in `manifests/upstream-pins.json` unless a change is (a) required for the unified build to function in CI, (b) recorded in the per-app guide's "Unified-layer deltas" section, and (c) verified by `tools/verify-tree.sh` allowlisting. No silent edits to upstream code, licenses, notices or app identity.
2. **Single source of truth.** Upstream pins, binary hashes, app identities and scan allowlist live only in `manifests/`. Tools and workflows read them; nothing duplicates them.
3. **Fail-closed integrity.** Binary restore and tree verification must fail the build on any hash mismatch. Never fall back to an unverified download.
4. **Zero mock data.** No placeholder APKs, no stub workflows, no fake release notes. A release ships only artifacts produced by a verified build of the pinned tree.
5. **Truthful status vocabulary.** Build states are reported exactly: `success`, `evaluation-signed`, `failed` — never "almost ready".

## 2. CI/CD rules (Product Brief §16.4)

- Third-party actions pinned to full commit SHAs — never to mutable tags.
- Minimal `GITHUB_TOKEN` permissions per job; read-all is the default; `contents: write` only in the release job.
- No `pull_request_target` with untrusted code execution; PR validation separated from privileged publishing.
- Release publishing runs in the `release` environment with concurrency cancellation; signing secrets only there.
- All workflow inputs validated; shell variables quoted; no expression injection into `run:` blocks.
- `paths` filters, job/step timeouts, bounded artifact retention on every workflow.

## 3. Binary policy

- No file >1 MB and no file with binary content is committed to git. Binaries are pinned in `manifests/binaries-manifest.json` (path, size, SHA-256, blob SHA-1, immutable URL) and restored by `tools/bootstrap-binaries.sh`.
- Restores verify SHA-256 before use; a mismatch aborts the build with the offending path.

## 4. Signing policy (Product Brief §15.5)

- No keystore, password or key material is ever committed, logged or attached to artifacts.
- Persistent per-app signing identities are created once by `signing-bootstrap.yml` using a short-lived, owner-provided `BOOTSTRAP_TOKEN`, then stored as encrypted GitHub Actions secrets.
- Per-build release keystores are prohibited (breaks in-place update continuity). Until bootstrap completes, CI emits clearly-labelled **evaluation** builds.
- Certificate fingerprints are recorded at bootstrap and re-verified at every release.

## 5. Change process

1. Edit → run `tools/verify-tree.sh` locally.
2. CI `unified-validation.yml` must pass (manifests, pins, scan).
3. `android-build.yml` matrix must build affected apps green.
4. Releases only from the protected release path with completed evidence (checksums, fingerprint, notes).
