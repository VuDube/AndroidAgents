#!/usr/bin/env python3
"""fix_kilo_dev_package.py - CI working-tree patch for the Kilo dev-edition
package-identity defect in agents/kilo-android/build.py.

ROOT CAUSE (proven on the shipped unified-11 APK, sha256 1954bc0f...):
Upstream `build.py --dev` rewrites ONLY the AndroidManifest text
(com.kl.ide -> com.kl.dev) and the embedded core/env payloads. The ~100 Java
sources still compile under `com.kl.ide.*`, and gen_android_config.py always
emits BuildConfig under PKG. The shipped APK therefore declares all six
manifest components under `com.kl.dev.*` (launcher, 3 activities, foreground
service, content provider) while classes.dex defines them under `com.kl.ide.*`
plus only the auto-generated com.kl.dev.R classes. Android instantiates
com.kl.dev.ui.launcher.LauncherDarkActivity at launch -> ClassNotFoundException
-> the process dies before any UI on EVERY device. The content provider would
kill the process at provider-install time even if the launcher resolved.

SECONDARY DEFECT (also upstream-wide; upstream prod APK v1.0.0-r2 ships it too):
AndroidManifest.xml hardcodes android:versionCode="1000001" and
android:versionName="1.0.0-r1" while config/app.env (upstream source of truth)
declares VERSION_CODE=1000005 / VERSION_NAME=1.0.0-r2. Classic `aapt package`
does not override attributes already present in the manifest (aapt2 link
semantics do not apply), so the flags build.py passes are silently ignored and
both dev and prod builds ship stale versions.

FIX (working tree only - the vendored tree stays byte-identical):
 1. dev mode: stage a rewritten copy of app/src/main/java (every *.java:
    com.kl.ide -> com.kl.dev; directory com/kl/ide -> com/kl/dev) and compile
    THAT instead of the pristine tree, so the dex namespace matches the
    manifest. Hardcoded package literals (authorities, paths) are rewritten
    consistently with the dev manifest and the rewritten core/env payloads.
 2. dev mode: relocate the generated BuildConfig.java from com/kl/ide to
    com/kl/dev (R.java is already generated under the dev package by aapt).
 3. dev mode: normalize android:versionCode/versionName in the staged dev
    manifest to the app.env values.
 4. prod mode: stage a manifest copy with the same version normalization
    (parity; prevents the stale-version defect in any future prod build).
 5. fail-closed invariants before javac: no com/kl/ide generated sources, no
    ide-named staged sources.

Usage: fix_kilo_dev_package.py <agents/kilo-android dir>
Exit 0 = patched; exit 1 = anchor mismatch (abort, never half-patch).
"""
import sys
from pathlib import Path

def die(msg):
    sys.stderr.write(f"[fix_kilo_dev_package] FATAL: {msg}\n")
    sys.exit(1)

def replace_once(text, old, new, label):
    n = text.count(old)
    if n != 1:
        die(f"anchor {label!r} matched {n} times (expected exactly 1); refusing to patch")
    return text.replace(old, new, 1)

def main(argv):
    if len(argv) != 2:
        die("usage: fix_kilo_dev_package.py <kilo-android-dir>")
    root = Path(argv[1])
    build_py = root / "build.py"
    if not build_py.is_file():
        die(f"missing {build_py}")
    text = build_py.read_text(encoding="utf-8")

    # ---- 0. import re (needed for version-attribute normalization) ----
    text = replace_once(
        text,
        "import os\nimport shutil",
        "import os\nimport re\nimport shutil",
        "import os",
    )

    # ---- 1. dev manifest: normalize version attributes from app.env ----
    text = replace_once(
        text,
        '        mtxt = manifest_xml.read_text(encoding="utf-8").replace(pkg, pkg_dev)\n'
        '        dev_manifest.write_text(mtxt, encoding="utf-8")',
        '        mtxt = manifest_xml.read_text(encoding="utf-8").replace(pkg, pkg_dev)\n'
        '        # CI FIX (dev identity): aapt package does not override manifest\n'
        '        # attributes already present, so the hardcoded stale values would\n'
        '        # ship (upstream shipped versionCode=1000001/1.0.0-r1 this way).\n'
        '        # Normalize to the app.env source of truth before aapt sees it.\n'
        '        mtxt = re.sub(r\'android:versionCode="[^"]*"\', f\'android:versionCode="{version_code}"\', mtxt)\n'
        '        mtxt = re.sub(r\'android:versionName="[^"]*"\', f\'android:versionName="{version_name}"\', mtxt)\n'
        '        dev_manifest.write_text(mtxt, encoding="utf-8")',
        "dev manifest staging",
    )

    # ---- 2. prod manifest: same version normalization on a staged copy ----
    text = replace_once(
        text,
        '    if not dev_mode:\n'
        '        shutil.copy2(gen_dir / "res/values/gen.xml", res_dir / "values/gen.xml")\n'
        '        target_manifest = manifest_xml\n',
        '    prod_manifest = staging_dir / "prod_manifest.xml"\n'
        '    if not dev_mode:\n'
        '        shutil.copy2(gen_dir / "res/values/gen.xml", res_dir / "values/gen.xml")\n'
        '        # CI FIX (version parity): stage a copy with app.env-normalized\n'
        '        # version attributes; see dev-mode comment above.\n'
        '        prod_manifest.parent.mkdir(parents=True, exist_ok=True)\n'
        '        ptxt = manifest_xml.read_text(encoding="utf-8")\n'
        '        ptxt = re.sub(r\'android:versionCode="[^"]*"\', f\'android:versionCode="{version_code}"\', ptxt)\n'
        '        ptxt = re.sub(r\'android:versionName="[^"]*"\', f\'android:versionName="{version_name}"\', ptxt)\n'
        '        prod_manifest.write_text(ptxt, encoding="utf-8")\n'
        '        target_manifest = prod_manifest\n',
        "prod manifest staging",
    )

    # ---- 3. dev mode: relocate generated BuildConfig into the dev package ----
    text = replace_once(
        text,
        "    # [8/12] Compile Java sources (javac --release 17)",
        '    if dev_mode:\n'
        '        # CI FIX (dev identity): gen_android_config emits BuildConfig under\n'
        '        # PKG (com.kl.ide) while aapt generated R under the dev package\n'
        '        # (com.kl.dev). Relocate BuildConfig so EVERY generated class lives\n'
        '        # in the dev namespace (dex == manifest) - otherwise the process\n'
        '        # dies with ClassNotFoundException at launch (see header comment).\n'
        '        gen_ide_dir = gen_dir / "com" / "kl" / "ide"\n'
        '        gen_dev_dir = gen_dir / "com" / "kl" / "dev"\n'
        '        gen_ide_bc = gen_ide_dir / "BuildConfig.java"\n'
        '        if not gen_ide_bc.is_file():\n'
        '            die(f"dev build: expected generated BuildConfig at {gen_ide_bc}")\n'
        '        gen_dev_dir.mkdir(parents=True, exist_ok=True)\n'
        '        (gen_dev_dir / "BuildConfig.java").write_text(\n'
        '            gen_ide_bc.read_text(encoding="utf-8").replace(pkg, pkg_dev),\n'
        '            encoding="utf-8",\n'
        '        )\n'
        '        gen_ide_bc.unlink()\n'
        '\n'
        '    # [8/12] Compile Java sources (javac --release 17)',
        "gen step boundary",
    )

    # ---- 4. dev mode: stage a rewritten source copy and compile that ----
    text = replace_once(
        text,
        '    java_sources = sorted(p.as_posix() for p in (PROJECT / "app/src/main/java").rglob("*.java"))',
        '    if dev_mode:\n'
        '        # CI FIX (dev identity): stage a rewritten copy of the Java sources\n'
        '        # so the dex namespace matches the dev manifest (com.kl.dev.*).\n'
        '        # Upstream --dev rewrites only the manifest + core/env payloads,\n'
        '        # leaving Java sources under com.kl.ide; the resulting APK declares\n'
        '        # components (launcher/service/provider) absent from classes.dex\n'
        '        # -> ClassNotFoundException at every launch. Working tree only;\n'
        '        # the vendored sources stay untouched.\n'
        '        dev_src = staging_dir / "dev_src"\n'
        '        shutil.copytree(PROJECT / "app/src/main/java", dev_src)\n'
        '        for jf in sorted(dev_src.rglob("*.java")):\n'
        '            jf.write_bytes(jf.read_bytes().replace(pkg.encode("ascii"), pkg_dev.encode("ascii")))\n'
        '        os.replace(dev_src / "com" / "kl" / "ide", dev_src / "com" / "kl" / "dev")\n'
        '        java_sources = sorted(p.as_posix() for p in dev_src.rglob("*.java"))\n'
        '    else:\n'
        '        java_sources = sorted(p.as_posix() for p in (PROJECT / "app/src/main/java").rglob("*.java"))',
        "java_sources staging",
    )

    # ---- 5. fail-closed invariants before javac ----
    text = replace_once(
        text,
        '    gen_sources = sorted(p.as_posix() for p in gen_dir.rglob("*.java"))\n'
        '    log(f"[8/12] javac (--release 17): {len(java_sources)} app + {len(gen_sources)} generated sources")',
        '    gen_sources = sorted(p.as_posix() for p in gen_dir.rglob("*.java"))\n'
        '    if dev_mode:\n'
        '        bad_src = [s for s in java_sources if "/com/kl/ide/" in s]\n'
        '        bad_gen = [s for s in gen_sources if "/com/kl/ide/" in s]\n'
        '        if bad_src or bad_gen:\n'
        '            die(f"dev identity invariant violated - ide-named sources remain: {bad_src + bad_gen}")\n'
        '        ide_leftover = sorted(str(p) for p in gen_dir.rglob("*.java") if "com/kl/ide" in str(p))\n'
        '        if ide_leftover:\n'
        '            die(f"dev identity invariant violated - ide-named generated files: {ide_leftover}")\n'
        '        log(f"[8/12] dev identity: {len(java_sources)} app sources staged under com/kl/dev (dex == manifest)")\n'
        '    log(f"[8/12] javac (--release 17): {len(java_sources)} app + {len(gen_sources)} generated sources")',
        "javac invariant gate",
    )

    build_py.write_text(text, encoding="utf-8")
    print("[fix_kilo_dev_package] patched build.py: dev-source rewrite + BuildConfig relocation + version normalization + invariant gates")
    return 0

if __name__ == "__main__":
    sys.exit(main(sys.argv))
