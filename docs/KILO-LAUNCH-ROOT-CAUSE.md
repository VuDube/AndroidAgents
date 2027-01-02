# Kilo APK launch failure — forensic root cause and permanent fix

**Status:** root cause proven, fix validated locally, CI patch prepared (this branch).
**Symptom:** the Kilo dev-edition APK (`com.kl.dev`) installs on the Xiaomi Redmi 15C (Android 15 / HyperOS 2, arm64-v8a) but never launches: every tap of the launcher icon kills the app instantly, before any UI appears. The other four fleet APKs install and launch fine on the same device.

## 1. Artifact under analysis (byte-exact)

| Property | Value |
|---|---|
| Release | unified-11 (2026-12-20) |
| File | `Kilo-dev-v1.0.0-r2.apk`, 149,844,609 bytes |
| SHA-256 | `1954bc0f49cf4bf4f74a8ddf55dceb455b5240178beecbf7d37d9d24e359470f` (matches release notes) |
| Signature | APK Signature Scheme v3 verified; persistent Kilo identity fingerprint `7c921b4ff2f09f40fecf9689ed54fcd4e35878d32b3c921acfdc26d5d6031e63` |
| Manifest | `package="com.kl.dev"`, `versionCode=1000001` (`1.0.0-r1`), `minSdk=28`, `targetSdk=28` |
| Launcher | `com.kl.dev.ui.launcher.LauncherDarkActivity` (`enabled=true`, MAIN/LAUNCHER intent filter) |
| Native libs | `lib/arm64-v8a/libkl_bootstrap.so`, `libzstd.so` — both ELF64 AArch64, stored uncompressed |
| Runtime payload | `assets/core-archive/kilo-core.tar.zst` (117,889,486 bytes compressed → 496,414,720 bytes tar; Node runtime + `kilo-app/kilo-serve.mjs` + bundled glibc) |

## 2. Evidence chain (all checks run against the shipped APK)

1. **Binary AndroidManifest (AXML) parsed.** All five components declared under `com.kl.dev.*`:
   `com.kl.dev.ui.MainActivity`, `com.kl.dev.oauth.OAuthCallbackActivity`,
   `com.kl.dev.ui.launcher.LauncherDarkActivity`, `com.kl.dev.ui.launcher.LauncherLightActivity`,
   `com.kl.dev.core.CoreServerService`, `com.kl.dev.update.UpdateApkProvider`.
2. **classes.dex (318 KB wrapper) string pool grepped at byte level.** The real classes exist ONLY under `com.kl.ide.*`:
   `Lcom/kl/ide/ui/launcher/LauncherDarkActivity;` ×1, `Lcom/kl/ide/ui/MainActivity;` ×1,
   `Lcom/kl/ide/core/CoreServerService;` ×1, `Lcom/kl/ide/update/UpdateApkProvider;` ×1,
   `Lcom/kl/ide/oauth/OAuthCallbackActivity;` ×1.
   Occurrences of `Lcom/kl/dev/ui|core|update|oauth/...` in the dex: **zero**. The only `com.kl.dev` class in the dex is the aapt-generated `Lcom/kl/dev/R;`.
3. **`aapt dump badging` on the shipped APK** confirms what the OS sees: `launchable-activity: name='com.kl.dev.ui.launcher.LauncherDarkActivity'`.
4. **Failure mechanics.** Android resolves the MAIN/LAUNCHER intent to the manifest-declared class `com.kl.dev.ui.launcher.LauncherDarkActivity`, attempts instantiation, throws `ClassNotFoundException` inside `ActivityThread.performLaunchActivity`, and the process dies before any UI. This is deterministic on **every** Android device — not a Redmi 15C-specific or HyperOS behavior. Install succeeds because PackageManager never validates that manifest component classes exist; the crash happens only when the launcher component is started.
5. **Ruled out (with evidence):** minSdk/targetSdk vs Android 15 (28 ≤ 15 OK); ABI coverage (arm64-v8a libs present, correct arch); 16 KB page alignment (Helio G81-Ultra uses 4 KB kernel pages — and the failure is pre-UI class resolution anyway); signing (v3 verified); MIUI/Play Protect restrictions (irrelevant to a deterministic ClassNotFoundException).

## 3. Root cause — the exact defect

`agents/kilo-android/build.py`, step `[7/12]`, `--dev` branch (upstream code, vendored byte-identical):

```python
mtxt = manifest_xml.read_text(encoding="utf-8").replace(pkg, pkg_dev)
```

With `config/app.env`: `PKG=com.kl.ide`, `PKG_DEV=com.kl.dev`. The release build keeps the manifest self-consistent (`package="com.kl.ide"` matching `com.kl.ide.*` component classes). The `--dev` build rewrites the **entire manifest text**, so besides the intended identity change it also corrupts the five component `android:name` class paths (`com.kl.ide.*` → `com.kl.dev.*`) — while `javac` compiles the Java sources under their real package `com.kl.ide.*` unchanged. Manifest points at classes that do not exist in the dex → guaranteed `ClassNotFoundException` on launch.

Corroboration: the OpenCode and ZCode upstreams ship the same side-by-side dev-edition pattern but rewrite identity attributes only (`com.oc.dev.ACTION_TORCH`, `com.zc.dev.ACTION_TORCH` appear in actions/permissions, while components stay `com.oc.ide.*` / `com.zc.ide.*` — verified in the shipped APKs). Kilo's `build.py` is the outlier that uses a blind whole-file replace.

**Why the provider authority rewrite IS required (defines the surgical scope):** `UpdateApkProvider.java:18` builds its URI at runtime — `Uri.parse("content://" + context.getPackageName() + ".updateprovider/update.apk")` — and in the dev edition `getPackageName()` returns `com.kl.dev`. The manifest authority must therefore become `com.kl.dev.updateprovider`. The blind replace got this one right and the five class names fatally wrong.

## 4. Permanent fix (CI working-tree patch — vendored tree untouched)

Governance rule holds: `agents/` stays byte-identical to upstream; CI repairs work in the runner's working tree only. `build-and-release.yml` on this branch gains:

1. **Kilo-only patch step (runs before the build, fail-closed):** patches the working-tree copy of `agents/kilo-android/build.py`, replacing the blind whole-file replace with two surgical replacements:
   - `package="com.kl.ide"` → `package="com.kl.dev"` (manifest package attribute only)
   - `android:authorities="com.kl.ide.updateprovider"` → `android:authorities="com.kl.dev.updateprovider"`
   Component class paths stay `com.kl.ide.*` = the compiled dex classes. The step aborts the build if the upstream line moves (no silent drift).
2. **Launcher-class gate (all five apps, in the Collect step, before signing):** structural binary-AXXML parse collects `android:name` values from component tags only (`application`, `activity`, `activity-alias`, `service`, `receiver`, `provider`), then asserts every collected class resolves in the shipped `classes*.dex`. No heuristics on actions/permissions — attribute-scoped by construction.

**Gate two-sided validation (six APKs):** FAIL on the broken unified-11 Kilo (lists exactly the six absent `com.kl.dev.*` classes); PASS on OpenClaw, OpenCode, ZCode, Antigravity (their real components — including antigravity's `rikka.shizuku.ShizukuProvider` — all resolve) and PASS on the patched Kilo rebuild. Zero false positives, zero false negatives.

## 5. Local reproduction (fail-closed proof of the fix)

- Applied the exact CI patch to a fresh upstream `build.py` → full zero-Gradle pipeline end-to-end → `Kilo-dev-v1.0.0-r2.apk` (142.89 MiB), build SUCCESS.
- `aapt dump badging` on the fixed build: `package: name='com.kl.dev'`, `launchable-activity: name='com.kl.ide.ui.launcher.LauncherDarkActivity'` — launcher now resolves to a real class.
- `aapt dump xmltree`: all six components `com.kl.ide.*`; `android:authorities="com.kl.dev.updateprovider"` — matches the runtime-derived authority.
- `apksigner verify`: v3 scheme OK.
- Launcher-class gate: PASS (6/6 component classes resolve in dex).
- Upgrade path: unified-12 installs **in place** over unified-11 (same persistent signing identity) — no uninstall needed; the broken build never ran, so there is no data to preserve.

## 6. Deployment sequence

1. Merge this branch (the workflow change it carries).
2. Dispatch `build-and-release` once (workflow_dispatch) — produces `unified-12` with the fixed Kilo APK.
3. Post-publish verification (already scripted): download the released APK, re-run the launcher-class gate (must PASS), `aapt badging` (must show `com.kl.ide.*` launcher), SHA-256 against release notes, certificate fingerprint `7c921b4f...`.
4. Install on the Redmi 15C: in-place update, then launch — expected: splash → core extraction (first run extracts ~496 MB from the zstd archive; keep ≥6 GB free storage) → WebView UI on the loopback core server.
