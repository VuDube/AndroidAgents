# Signing Model — one-time bootstrap, persistent identities

**Policy authority:** APEX Product Brief §15.5–§15.6. **Rule:** key material is never committed, logged or attached to artifacts; per-build release keystores are prohibited (they break in-place update continuity).

## What exists in CI (actual workflow files)

- `build-and-release.yml` decides the signing mode per app (in its *Collect APK artifacts* step):
  - **Persistent identity** — if the repository secrets `AA_<APP>_KEYSTORE_B64`, `AA_<APP>_KEYSTORE_PASS`, `AA_<APP>_KEY_ALIAS` exist (created once by the bootstrap), every shipped APK is re-signed with that stable identity (`apksigner sign`; zipalign alignment preserved), verified with `apksigner verify --print-certs`, and the certificate SHA-256 fingerprints are embedded in the release notes → in-place updates work.
  - **Evaluation mode** — otherwise an ephemeral debug keystore (the build scripts' own fallback) signs the APKs and the release notes say so plainly. First installs are safe; in-place updates are not, until bootstrap.
- `signing-bootstrap.yml` (manual run) generates one **RSA-4096 / 30-year** keystore per app, stores all material as encrypted GitHub Actions secrets (15 secrets: `AA_{OPENCLAW,KILO,OPENCODE,ZCODE,ANTIGRAVITY}_{KEYSTORE_B64,KEYSTORE_PASS,KEY_ALIAS}`), prints the certificate fingerprints, then destroys the local copies.
- The public fingerprint record lives in `signing/key-inventory.json` (no key material, ever).

## Executed state (2026-12-20)

- Bootstrap run `50657884414` **GREEN**: all 15 `AA_*` secrets provisioned and API-verified.
- Release `unified-10` (run `50659506772`) **GREEN**: every APK re-signed with the persistent identities; fingerprints verified by `apksigner verify --print-certs` and published in the release notes (see `signing/key-inventory.json`). That run is the **restore test**: secrets were decoded from Actions secrets into working signatures.
- Defects fixed en route (evidence in the commit messages):
  - `b2e3dc2` — bootstrap fingerprint grep matched neither keytool's `Certificate fingerprint (SHA-256):` (reproduced byte-exact locally); now matches both old and new keytool wording and tees to stdout.
  - `885671f` — release re-sign step grepped apksigner output for `SHA-256 fingerprint`, but apksigner prints `SHA-256 digest:`; the `set -e` miss killed the step silently. Now tool-agnostic + `tee`-visible.
  - `70e6bff` — release-notes checksum block rendered empty because `echo "```"` performed backtick command substitution (reproduced locally); fences single-quoted.

## Owner procedure (as executed, one time)

1. Provide the bootstrap credential as the repository secret `BOOTSTRAP_TOKEN` (a fine-grained PAT with Secrets write on this repo).
2. Run **Actions → signing-bootstrap**. Wait for green.
3. Copy the certificate fingerprints into your release-verification records (`signing/key-inventory.json` in-repo carries them).
4. **Delete the `BOOTSTRAP_TOKEN` secret and revoke/rotate the PAT.** The signing secrets persist; the bootstrap credential is gone.

Per §15.5: this one-time authorization step is unavoidable for privileged secret provisioning — the normal `GITHUB_TOKEN` must not (and cannot) create repository secrets.

## Protection of the bootstrap path

- `signing-bootstrap.yml` runs only via `workflow_dispatch` in the `signing` environment. Re-running it **rotates all five identities** and requires a one-time reinstall on every device (breaking change). The owner may add required-reviewer protection to the `signing` environment in *Settings → Environments* so no accidental dispatch can regenerate the identities.

## Recovery and rotation (§15.6)

- Key inventory: the 15 secret names are documented in `signing-bootstrap.yml` (no material, ever); the public fingerprints are in `signing/key-inventory.json` and re-verified by `apksigner verify --print-certs` at every release.
- Loss scenario: if secrets are deleted without backup, identities are lost — keep your own encrypted backup of the key material if you rely on the identities for production updates. A **restore test** (re-decode + verify fingerprint) is the only proof of recovery; do not claim recovery until it has passed.
- Compromise: rotate by re-running bootstrap with a fresh `BOOTSTRAP_TOKEN` and publishing a discontinuity notice; users must reinstall once (identities change).
