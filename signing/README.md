# Signing Model — one-time bootstrap, persistent identities

**Policy authority:** APEX Product Brief §15.5–§15.6. **Rule:** key material is never committed, logged or attached to artifacts; per-build release keystores are prohibited (they break in-place update continuity).

## What exists in CI

- `android-build.yml` decides the signing mode per app:
  - **Persistent identity** — if the repository secrets `AA_<APP>_KEYSTORE_B64`, `AA_<APP>_KEYSTORE_PASS`, `AA_<APP>_KEY_ALIAS` exist (created once by the bootstrap), every build signs with that stable identity → in-place updates work.
  - **Evaluation mode** — otherwise an ephemeral keystore is generated per build and the release notes say so plainly. First installs are safe; in-place updates are not, until bootstrap.
- `signing-bootstrap.yml` (manual run) generates one **RSA-4096 / 30-year** keystore per app, stores all material as encrypted GitHub Actions secrets, prints the certificate fingerprints to the job summary, then destroys the local copies.

## Owner procedure (one time, ~10 minutes)

1. Create a **short-expiry fine-grained PAT** for this repository only, with **Actions: write** (secret management) permission. Nothing else.
2. In this repo: **Settings → Secrets and variables → Actions → New repository secret** — name `BOOTSTRAP_TOKEN`, value = the PAT.
3. **Actions → signing-bootstrap → Run workflow.** Wait for green.
4. Copy the certificate fingerprints from the job summary into your release-verification records.
5. **Delete the `BOOTSTRAP_TOKEN` secret and revoke the PAT.** The signing secrets persist; the bootstrap credential is gone.

Per §15.5: this one-time authorization step is unavoidable for privileged secret provisioning — the normal `GITHUB_TOKEN` must not (and cannot) create repository secrets.

## Recovery and rotation (§15.6)

- Key inventory: the 15 secret names are documented in `signing-bootstrap.yml` (no material, ever).
- Fingerprints: recorded in the bootstrap job summary; re-verified by `apksigner verify --print-certs` at every release.
- Loss scenario: if secrets are deleted without backup, identities are lost — document this in your own encrypted backup strategy before relying on the identities for production updates. A **restore test** (re-decode + verify fingerprint) is the only proof of recovery; do not claim recovery until it has passed.
- Compromise: rotate by re-running bootstrap with a new `BOOTSTRAP_TOKEN` and publishing a discontinuity notice; users must reinstall once (identities change).

## Where the fingerprints are checked

Every CI build prints `apksigner verify --print-certs`; `android-release.yml` embeds the fingerprints in release notes; the release job runs in the protected `release` environment.
