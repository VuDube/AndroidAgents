# SECURITY.md — Security Model & Evidence

## 1. Trust model

This repository vendors third-party agent platforms that execute AI-driven tool calls on-device. The security posture is: **pin everything, verify everything, fail closed.**

- Vendored source pinned to immutable upstream commit SHAs (`manifests/upstream-pins.json`).
- Binary payloads pinned by SHA-256; restore aborts on any mismatch (`tools/bootstrap-binaries.sh`).
- CI uses minimal-token permissions; release publishing isolated; third-party actions SHA-pinned.

## 2. Secret-scan policy (VAULT-strict posture)

`unified-validation.yml` scans the **entire tree** (no directory exemptions) for: GitHub tokens (`ghp_`, `github_pat_`), Anthropic keys (`sk-ant-`), generic `sk-` keys ≥20 chars, AWS access keys, Slack tokens, Google API keys (`AIzaSy`), and PEM private key blocks.

**Explicit allowlist (`manifests/scan-allowlist.json`):** exactly one entry —

- `agents/antigravity-android/web/main.js` contains Google's *public-by-design* web feedback API key (`feedback-pa.googleapis.com` submit endpoint). This key ships inside Google's own web products and Chromium builds; it is an identifier, not a secret, and is server-side restricted by Google. It originates from the pristine upstream Antigravity web bundle (upstream commit `138764e0d968ab8ca10181bb1ffd2dc82055807f`) and is allowlisted by exact file SHA-256. Any change to that file's hash voids the allowlist entry and fails CI.

Forensic scan evidence (pinned trees): 4/5 repos clean; 1 documented finding as above. No GitHub/AWS/Slack/PEM credentials anywhere.

## 3. Runtime security properties of the vendored apps

- **No root, no Termux, no PRoot, no Docker.** Cores execute via direct kernel `execve()` from app-private storage; `TARGET_SDK=28` preserves the W^X-free execution path (documented in upstream `config/app.env`).
- **Android Keystore AES-256-GCM** protects stored provider credentials (upstream feature, OpenClaw-class apps).
- **RSA-4096 v1+v2+v3 signed APKs** — production releases verify all three signature schemes (enforced by upstream `09b-verify.sh`; v1 required for Huawei/HarmonyOS compatibility).
- **Shizuku/ADB optional** — `rish` tooling is bundled but inert unless the user explicitly grants shell-level access.
- Package-ID prefix rewriting (`len("com.termux") == 10` trick, Kilo `config/app.env`) is a documented upstream technique enabling zero-PRoot ELF prefix rewriting — reviewed, no elevation path.

## 4. Build & supply-chain security

| Control | Implementation |
|---|---|
| Deterministic inputs | Pinned commits + SHA-256 binary manifest |
| Toolchain | Vendored `android.jar` + `r8.jar`; host tools from runner image |
| Signature continuity | §15.5 model: one-time bootstrap → persistent per-app Actions secrets; per-build keystores prohibited |
| Artifact integrity | `SHA256SUMS.txt` + certificate fingerprint in every release |
| Secret hygiene | No secrets in git/logs/artifacts; `BOOTSTRAP_TOKEN` short-lived, revoked after use |

## 5. Incident response

Suspected secret leak → rotate the credential at its provider immediately; open an issue in this repo with the affected path (do not paste the secret); CI allowlist voids itself on any hash change of allowlisted files. Suspected malicious upstream change → re-pin from a reviewed tag, re-run the forensic scan, and require two-person review before the next release.

## 6. Reporting

Report vulnerabilities via GitHub Security Advisory ("Report a vulnerability" on this repository). For upstream app vulnerabilities, report to Yhoanes on the respective upstream repository — links in `ATTRIBUTION.md`.
