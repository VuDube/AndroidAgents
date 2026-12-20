# GOVERNANCE — Binding Engineering Rules

Derived from APEX-AI-OS `AGENTS.md` and the Product Brief §15–§16. These rules bind every change to this repository.

## 1. Non-negotiable rules

1. **Upstream fidelity.** Files under `agents/<app>/` must remain byte-identical to the pinned upstream commit in `manifests/upstream-pins.json` unless a change is (a) required for the unified build to function in CI, (b) recorded in the per-app guide's "Unified-layer deltas" section, and (c) verified by `tools/verify-tree.sh` allowlisting. No silent edits to upstream code, licenses, notices or app identity.
2. **Single source of truth.** Upstream pins, integrity manifests, app identities and scan allowlist live only in `manifests/`. Tools and workflows read them; nothing duplicates them.
3. **Fail-closed integrity.** Import fetches must match the pinned commit exactly; verification and binary restore must fail on any hash mismatch. Never fall back to an unverified download.
4. **Zero mock data.** No placeholder APKs, no stub workflows, no fake release notes. A release ships only artifacts produced by a verified build of the pinned tree.
5. **Truthful status vocabulary.** Build states are reported exactly: `success`, `evaluation-signed`, `failed` — never "almost ready".

## 2. CI/CD rules (Product Brief §16.4)

- Third-party actions pinned to full commit SHAs — never to mutable tags.
- Minimal `GITHUB_TOKEN` permissions per job; read-all is the default; `contents: write` only where required (import, release, signing bootstrap).
- No `pull_request_target` with untrusted code execution; PR validation separated from privileged publishing.
- Release publishing carries checksums, fingerprints and honest signing-mode notes; signing secrets only in the bootstrap flow.
- All workflow inputs validated; shell variables quoted; no expression injection into `run:` blocks.
- `paths` filters, job/step timeouts, bounded artifact retention on every workflow.

## 3. Import & integrity policy

- The five upstream trees are imported **byte-identical** by `.github/workflows/import-upstream.yml` at the pinned commits — including the large binary payloads (agent cores, bootstrap images, vendored `android.jar`/`r8.jar`). Largest file 83.3 MB (< GitHub's 100 MB per-file hard limit).
- Every import is proven, not assumed: the fetched HEAD must equal the pin or the job aborts; each app directory carries a `.upstream-verified` marker with its pin; `tools/generate-import-manifests.py` records per-file SHA-256 + git blob SHA-1 for every payload in `manifests/vendor-index.json` and `manifests/binaries-manifest.json`.
- `tools/bootstrap-binaries.sh` remains the deterministic repair path: any missing/corrupt payload can be re-fetched from its immutable pinned URL with SHA-256 verification, fail-closed.
- Upstream repo drift is deliberate-by-absence: pins never move automatically. Re-pinning requires a reviewed change to `manifests/upstream-pins.json` + audit note.

## 4. Signing policy (Product Brief §15.5)

- No keystore, password or key material is ever committed, logged or attached to source trees.
- CI builds default to **debug-signed evaluation builds** (installable, honest, clearly labelled). Persistent per-app release identities are created once by `signing-bootstrap.yml` using a short-lived, owner-provided `BOOTSTRAP_TOKEN`, then stored as encrypted GitHub Actions secrets.
- Per-build release keystores are prohibited (breaks in-place update continuity).
- Certificate fingerprints are recorded at bootstrap and re-verified at every release.

## 5. Change process

1. Edit → run `tools/verify-tree.sh` locally.
2. CI `unified-validation.yml` must pass (manifests, pins, scan).
3. `build-and-release.yml` must build affected apps green.
4. Releases only from the protected release path with completed evidence (checksums, fingerprints, notes).
