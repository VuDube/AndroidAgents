# RELEASES.md — Download, verify, install, update (Redmi 15C acceptance procedure)

## 1. What is in a release

Every release on the [Releases page](../../releases) contains, per APEX Product Brief §15.8:

- **raw `.apk` files** — one per app, directly downloadable (never ZIP-only): OpenClaw, Kilo, OpenCode, ZCode, Antigravity (+ Dev editions where built);
- **`SHA256SUMS.txt`** — checksums for every APK;
- **release notes** — per-app versions, package identities, signing-certificate fingerprints, compatibility statement;
- provenance links to the pinned upstream commits (`manifests/upstream-pins.json`) and the build run.

## 2. Verify before installing (two minutes, no skills needed)

On a computer (recommended):
```bash
sha256sum OpenClaw-v2026.12.1-r1.apk     # or certutil -hashfile <file> SHA256 on Windows
# compare with the matching line in SHA256SUMS.txt — must match exactly
```
On the phone: any checksum app from a trusted source can compute SHA-256; compare the same way. **A mismatch means the file is not the one CI produced — delete it and re-download.**

## 3. Install on Android

1. Open the downloaded APK → Android asks to allow installs from your browser/file manager → allow → Install.
2. First launch extracts the agent runtime (1–2 minutes). Keep ≥ 1.2 GB free (Antigravity: ~2 GB).
3. Sign in / paste your provider API key inside the app's own settings screen. Never paste API keys anywhere else.

**Identity map** (which icon is which app):

| App | Package | Min Android | Notes |
|---|---|---|---|
| OpenClaw | `com.ow.app` | 9 (API 28) | Dev edition: `com.ow.dev`, port 18790 |
| Kilo | `com.kl.ide` | 9 (API 28) | Dev: `com.kl.dev`, 45258 |
| OpenCode | `com.oc.ide` | 9 (API 28) | Dev: `com.oc.dev`, 45168 |
| ZCode | `com.zc.ide` | 9 (API 28) | Dev: `com.zc.dev`, 45208 |
| Antigravity | `com.agy` | 7 (API 24) | Dev: `com.agy.dev`, 45158 |

## 4. Update in place

- **Release-signed builds** (after the one-time signing bootstrap, `signing/README.md`): install the newer APK directly over the old one — signature continuity preserves your data.
- **Evaluation builds** (labelled in release notes): per-build signatures differ by design; uninstall the old app first (or use it side-by-side via Dev editions). This is deliberate and honest — per-build release keystores are prohibited by the platform's signing policy (§15.5).

## 5. Redmi 15C acceptance procedure (Product Brief §15.4 step 15)

Perform once per release and record results in the release's verification discussion:

1. Complete the Phase-0 device discovery gate (`DEVICE-PROFILE.md`).
2. Download the APK from this repo's Releases **on the device** (Chrome download is resumable).
3. Verify SHA-256 (§2).
4. Install → launch → confirm runtime extraction completes.
5. Exercise one light skill (e.g., ask the agent to build a small document).
6. Reboot → relaunch → confirm state survived.
7. Install the next release **over** this one (when release-signed) → confirm data survived.
8. Record: RAM/storage before+after, extraction time, any process kills, thermal behavior.

## 6. Rollback and cleanup

- Uninstall resets an app completely (runtime + data).
- Dev editions are independent apps — you can keep the previous release as a Dev-edition install while upgrading the production one.
- If an APK will not install: check you downloaded the correct ABI (`arm64-v8a` only — all five apps are ARM64-native; they will not install on 32-bit-only devices) and Android version floor (§3 table).
