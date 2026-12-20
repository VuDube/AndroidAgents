#!/usr/bin/env python3
"""
build.py - OpenClaw for Android (com.ow.app) deterministic zero-Gradle production APK builder.

Works natively on Windows, Linux, and macOS (Python 3.14+ with built-in compression.zstd,
JDK javac/java/keytool, Android SDK aapt/zipalign/apksigner, and prebuilt/compiled ARM64
Rust libow_bootstrap.so + libzstd.so + ow-box).

Usage:
  python build.py           # Production RSA-4096 signed APK -> dist/OpenClaw-v2026.12.1-r1.apk
  python build.py --dev     # Side-by-side dev APK (com.ow.dev, port 18790)
"""

import compression.zstd as zstd
import hashlib
import io
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tarfile
import time
import zipfile

PROJECT = pathlib.Path(__file__).resolve().parent


def log(msg: str):
    print(f"[build] {msg}", flush=True)


def die(msg: str):
    sys.stderr.write(f"[FATAL] {msg}\n")
    sys.exit(1)


def parse_env_file(path: pathlib.Path) -> dict:
    data = {}
    if not path.is_file():
        return data
    for raw in path.read_text("utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        k = k.strip()
        v = v.strip()
        if len(v) >= 2 and v[0] == v[-1] and v[0] in ('"', "'"):
            v = v[1:-1]
        data[k] = v
    return data


def find_android_build_tool(name: str) -> str:
    # Check PATH first
    found = shutil.which(name)
    if found:
        return found
    sdk_roots = [
        os.environ.get("ANDROID_HOME"),
        os.environ.get("ANDROID_SDK_ROOT"),
        os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk"),
        os.path.expanduser("~/Android/Sdk"),
    ]
    exts = (".exe", ".bat", ".cmd", "") if os.name == "nt" else ("",)
    for root in sdk_roots:
        if not root or not os.path.isdir(root):
            continue
        bt_dir = pathlib.Path(root) / "build-tools"
        if not bt_dir.is_dir():
            continue
        for ver in sorted(bt_dir.iterdir(), reverse=True):
            for ext in exts:
                cand = ver / (name + ext)
                if cand.is_file():
                    return str(cand)
    die(f"Missing Android build tool: {name}")
    return ""


def sha256_file(path: pathlib.Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def ensure_lf_text_copy(src: pathlib.Path, dst: pathlib.Path):
    raw = src.read_bytes()
    # Normalize text scripts (shebang / shell / json / md / pem / conf) to Unix LF
    if raw.startswith(b"#!") or src.suffix in (".sh", ".awk", ".conf", ".md", ".json", ".js", ".css", ".pem", ".crt"):
        raw = raw.replace(b"\r\n", b"\n")
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_bytes(raw)


def copy_tree_clean(src: pathlib.Path, dst: pathlib.Path):
    for dp, dns, fns in os.walk(src):
        dns[:] = [d for d in dns if d not in ("target", "__pycache__", ".git")]
        rel = os.path.relpath(dp, src)
        out_dir = dst if rel == "." else dst / rel
        out_dir.mkdir(parents=True, exist_ok=True)
        for fn in fns:
            ensure_lf_text_copy(pathlib.Path(dp) / fn, out_dir / fn)


def verify_zstd_stream(path: pathlib.Path):
    with open(path, "rb") as f:
        magic = f.read(4)
        if magic != b"\x28\xb5\x2f\xfd":
            die(f"Not a valid Zstandard file: {path}")
        f.seek(0)
        with zstd.ZstdFile(f, "rb") as zf:
            while zf.read(1 << 20):
                pass


def rewrite_dev_core_tar_zst(src_tzst: pathlib.Path, dst_tzst: pathlib.Path, src_pkg: str, dst_pkg: str):
    sb, db = src_pkg.encode("ascii"), dst_pkg.encode("ascii")
    assert len(sb) == len(db)
    opts = {
        zstd.CompressionParameter.compression_level: 7,
        zstd.CompressionParameter.nb_workers: min(8, os.cpu_count() or 4),
    }
    with open(src_tzst, "rb") as inf, open(dst_tzst, "wb") as outf:
        with zstd.ZstdFile(inf, "rb") as zin, zstd.ZstdFile(outf, "wb", options=opts) as zout:
            with tarfile.open(fileobj=zin, mode="r|") as tin, tarfile.open(fileobj=zout, mode="w|", format=tarfile.PAX_FORMAT) as tout:
                for m in tin:
                    if m.isfile() and (m.name.startswith("bin/") or m.name.startswith("lib/") or m.name.endswith(".so") or m.name.endswith(".node")):
                        raw = tin.extractfile(m).read()
                        if sb in raw:
                            raw = raw.replace(sb, db)
                        m.size = len(raw)
                        tout.addfile(m, io.BytesIO(raw))
                    elif m.isfile():
                        tout.addfile(m, tin.extractfile(m))
                    else:
                        tout.addfile(m)


def ensure_core_archive(core_src: pathlib.Path):
    """Reassemble core/openclaw-core.tar.zst from GitHub-safe .part-* chunks if absent, and verify SHA-256."""
    sha_file = core_src.with_name(core_src.name + ".sha256")
    if not core_src.is_file():
        parts = sorted(core_src.parent.glob(core_src.name + ".part-*"))
        if not parts:
            die(f"Required core archive missing: {core_src} (and no .part-* chunks found)")
        log(f"  reassembling {core_src.name} from {len(parts)} repository chunks...")
        tmp = core_src.with_name(core_src.name + ".tmp")
        with open(tmp, "wb") as out:
            for part in parts:
                with open(part, "rb") as pf:
                    shutil.copyfileobj(pf, out, 4 * 1024 * 1024)
        os.replace(tmp, core_src)
    if sha_file.is_file():
        expected = sha_file.read_text("utf-8").strip().split()[0].lower()
        actual = sha256_file(core_src).lower()
        if expected != actual:
            die(f"{core_src.name} SHA-256 mismatch: expected {expected}, got {actual}")


def verify_core_tar_zst_entries(tzst: pathlib.Path):
    required = {
        "bin/node.elf",
        "lib/ld-linux-aarch64.so.1",
        "lib/libc.so.6",
        "lib/libstdc++.so.6",
        "lib/libutil.so.1",
        "openclaw-app/android-preload.mjs",
        "openclaw-app/node_modules/openclaw/openclaw.mjs",
        "openclaw-app/node_modules/openclaw/dist/control-ui/index.html",
    }
    found = set()
    with open(tzst, "rb") as f:
        with zstd.ZstdFile(f, "rb") as zf:
            with tarfile.open(fileobj=zf, mode="r|") as tf:
                for m in tf:
                    if m.name in required:
                        found.add(m.name)
                        if m.name == "bin/node.elf":
                            hdr = tf.extractfile(m).read(64)
                            if hdr[:4] != b"\x7fELF" or hdr[4] != 2 or hdr[18] != 0xB7:
                                die("bin/node.elf is not ELF64 AArch64")
                        if found == required:
                            break
    missing = required - found
    if missing:
        die(f"openclaw-core.tar.zst missing required entries: {sorted(missing)}")


def main():
    t0 = time.time()
    dev_mode = "--dev" in sys.argv[1:]
    app_env = parse_env_file(PROJECT / "config" / "app.env")
    pkg = app_env["PKG"]
    pkg_dev = app_env["PKG_DEV"]
    app_name = app_env["APP_NAME"]
    app_name_dev = app_env["APP_NAME_DEV"]
    version_code = app_env["VERSION_CODE"]
    version_name = app_env["VERSION_NAME"]
    core_version = app_env["CORE_VERSION"]
    port = app_env["PORT"]
    port_dev = app_env["PORT_DEV"]
    min_api = app_env.get("MIN_API", "28")
    target_sdk = app_env.get("TARGET_SDK", "28")

    aapt = find_android_build_tool("aapt")
    zipalign = find_android_build_tool("zipalign")
    apksigner = find_android_build_tool("apksigner")
    javac = shutil.which("javac") or die("Missing javac")
    java = shutil.which("java") or die("Missing java")

    android_jar = PROJECT / "tools" / "android.jar"
    r8_jar = PROJECT / "tools" / "r8.jar"
    core_src = PROJECT / "core" / "openclaw-core.tar.zst"
    bootstrap_src = PROJECT / "env" / "bootstrap" / "bootstrap.tar.zst"
    prebuilt_zstd = PROJECT / "tools" / "rust-bootstrap" / "prebuilt" / "arm64-v8a" / "libzstd.so"
    prebuilt_boot = PROJECT / "tools" / "rust-bootstrap" / "prebuilt" / "arm64-v8a" / "libow_bootstrap.so"

    ensure_core_archive(core_src)
    for p in (android_jar, r8_jar, core_src, bootstrap_src, prebuilt_zstd, prebuilt_boot):
        if not p.is_file():
            die(f"Required input missing: {p}")

    build_dir = PROJECT / "build"
    dist_dir = PROJECT / "dist"
    dist_dir.mkdir(parents=True, exist_ok=True)
    for rel in ("staging", "gen", "obj", "dex", "apk", "res", "AndroidManifest.xml", "unaligned.apk", "aligned.apk"):
        target = build_dir / rel
        if target.is_dir():
            shutil.rmtree(target)
        elif target.exists():
            target.unlink()

    stage_dir = build_dir / "staging"
    gen_dir = build_dir / "gen"
    obj_dir = build_dir / "obj"
    dex_dir = build_dir / "dex"
    stage_apk = build_dir / "apk"
    stage_assets = stage_apk / "assets"
    rt_dir = stage_assets / "runtime"
    for d in (stage_dir, gen_dir, obj_dir, dex_dir, stage_assets, rt_dir):
        d.mkdir(parents=True, exist_ok=True)

    active_pkg = pkg_dev if dev_mode else pkg
    active_name = app_name_dev if dev_mode else app_name
    active_port = port_dev if dev_mode else port
    out_apk = dist_dir / (f"OpenClaw-Dev-v{version_name}.apk" if dev_mode else f"OpenClaw-v{version_name}.apk")

    # [0/12] Generate BuildConfig.java + gen.xml
    log(f"[0/12] configure edition ({'DEV' if dev_mode else 'PRODUCTION'}: {active_pkg}, '{active_name}', port={active_port})")
    env_gen = os.environ.copy()
    env_gen["DEV_MODE"] = "1" if dev_mode else "0"
    subprocess.check_call([sys.executable, str(PROJECT / "build" / "tools" / "gen_android_config.py"),
                           str(PROJECT / "config" / "app.env"), str(gen_dir)], env=env_gen)

    # Prepare res + AndroidManifest.xml
    target_res = build_dir / "res"
    shutil.copytree(PROJECT / "app" / "src" / "main" / "res", target_res)
    shutil.copy2(gen_dir / "res" / "values" / "gen.xml", target_res / "values" / "gen.xml")

    manifest_txt = (PROJECT / "app" / "src" / "main" / "AndroidManifest.xml").read_text("utf-8")
    manifest_txt = re.sub(r'android:versionCode="[^"]*"', f'android:versionCode="{version_code}"', manifest_txt, count=1)
    manifest_txt = re.sub(r'android:versionName="[^"]*"', f'android:versionName="{version_name}"', manifest_txt, count=1)
    if dev_mode:
        manifest_txt = manifest_txt.replace(f'package="{pkg}"', f'package="{pkg_dev}"', 1)
        manifest_txt = manifest_txt.replace(f'android:authorities="{pkg}.updateprovider"', f'android:authorities="{pkg_dev}.updateprovider"')
    target_manifest = build_dir / "AndroidManifest.xml"
    target_manifest.write_text(manifest_txt, "utf-8", newline="\n")

    # [1/12] Stage & verify openclaw-core.tar.zst
    log("[1/12] stage & verify openclaw-core.tar.zst")
    staged_core = stage_dir / "openclaw-core.tar.zst"
    if dev_mode and len(pkg) == len(pkg_dev):
        log(f"  --dev: rewriting 10-byte prefix {pkg} -> {pkg_dev} inside openclaw-core.tar.zst")
        rewrite_dev_core_tar_zst(core_src, staged_core, pkg, pkg_dev)
    else:
        shutil.copy2(core_src, staged_core)
    verify_core_tar_zst_entries(staged_core)
    log(f"  verified openclaw-core.tar.zst ({staged_core.stat().st_size / 1048576:.2f} MB)")

    # [2/12] Stage native ARM64 JNI libraries (libzstd.so + libow_bootstrap.so)
    log("[2/12] stage native Rust ARM64 JNI libs (libzstd.so + libow_bootstrap.so)")
    stage_jni = stage_apk / "lib" / "arm64-v8a"
    stage_jni.mkdir(parents=True, exist_ok=True)
    shutil.copy2(prebuilt_zstd, stage_jni / "libzstd.so")
    shutil.copy2(prebuilt_boot, stage_jni / "libow_bootstrap.so")

    # [3/12] Assemble assets/runtime + assets/web + assets/env
    log("[3/12] assemble assets/runtime + assets/web + assets/env")
    copy_tree_clean(PROJECT / "core" / "tools", rt_dir / "bin")
    copy_tree_clean(PROJECT / "core" / "certs", rt_dir / "certs")
    copy_tree_clean(PROJECT / "core" / "seed", rt_dir / "seed")
    if (PROJECT / "core" / "bundled-skills").is_dir():
        copy_tree_clean(PROJECT / "core" / "bundled-skills", rt_dir / "bundled-skills")

    copy_tree_clean(PROJECT / "web", stage_assets / "web")
    copy_tree_clean(PROJECT / "env" / "pkg", stage_assets / "env" / "pkg")
    copy_tree_clean(PROJECT / "env" / "overlay", stage_assets / "env" / "overlay")

    # [4/12] Generate assets/runtime/manifest.json
    log("[4/12] generate assets/runtime/manifest.json")
    manifest_files = {}
    for dp, _, fns in os.walk(rt_dir):
        for fn in sorted(fns):
            full = pathlib.Path(dp) / fn
            rel = full.relative_to(rt_dir).as_posix()
            manifest_files[rel] = sha256_file(full)
    core_sha = sha256_file(staged_core)
    rt_manifest = {
        "core_version": core_version,
        "core_archive": "openclaw-core.tar.zst",
        "core_archive_sha256": core_sha,
        "files": manifest_files,
    }
    (rt_dir / "manifest.json").write_text(json.dumps(rt_manifest, indent=2, sort_keys=True) + "\n", "utf-8", newline="\n")
    log(f"  manifest.json: {len(manifest_files)} runtime files, core_sha256={core_sha[:16]}...")

    # [5/12] aapt: generate R.java
    log(f"[5/12] aapt: generate R.java (minSdk={min_api}, targetSdk={target_sdk})")
    subprocess.check_call([
        aapt, "package", "-f", "-m",
        "--custom-package", pkg,
        "--min-sdk-version", min_api,
        "--target-sdk-version", target_sdk,
        "-J", str(gen_dir),
        "-M", str(target_manifest),
        "-S", str(target_res),
        "-I", str(android_jar),
    ])

    # [6/12] javac (UTF-8, --release 17)
    java_sources = sorted(p.as_posix() for p in (PROJECT / "app" / "src" / "main" / "java").rglob("*.java"))
    gen_sources = sorted(p.as_posix() for p in gen_dir.rglob("*.java"))
    log(f"[6/12] javac: compiling {len(java_sources)} app sources + {len(gen_sources)} generated sources")
    arglist = build_dir / "javac_args.txt"
    arglist.write_text("\n".join(f'"{s}"' for s in (gen_sources + java_sources)), "utf-8")
    subprocess.check_call([
        javac, "--release", "17", "-encoding", "UTF-8",
        "-d", str(obj_dir),
        "-cp", str(android_jar),
        f"@{arglist}",
    ])
    arglist.unlink(missing_ok=True)

    # [7/12] D8 -> classes.dex
    class_files = sorted(p.as_posix() for p in obj_dir.rglob("*.class"))
    log(f"[7/12] d8: converting {len(class_files)} .class files -> classes.dex (min-api {min_api})")
    d8_args = build_dir / "d8_args.txt"
    d8_args.write_text("\n".join(class_files), "utf-8")
    subprocess.check_call([
        java, "-cp", str(r8_jar), "com.android.tools.r8.D8",
        "--output", str(dex_dir),
        "--lib", str(android_jar),
        "--min-api", min_api,
        f"@{d8_args}",
    ])
    d8_args.unlink(missing_ok=True)
    dex_file = dex_dir / "classes.dex"
    if not dex_file.is_file():
        die("d8 produced no classes.dex")

    # [8/12] aapt package base APK (without .tar.zst so they are injected strictly ZIP_STORED)
    unaligned_apk = build_dir / "unaligned.apk"
    log("[8/12] aapt package + inject classes.dex + lib/arm64-v8a/*.so + ZIP_STORED .tar.zst archives")
    subprocess.check_call([
        aapt, "package", "-f",
        "--min-sdk-version", min_api,
        "--target-sdk-version", target_sdk,
        "-M", str(target_manifest),
        "-S", str(target_res),
        "-A", str(stage_assets),
        "-I", str(android_jar),
        "-F", str(unaligned_apk),
    ])

    # Inject classes.dex, lib/arm64-v8a/*.so (DEFLATED or STORED 4KB aligned), and ZIP_STORED .tar.zst archives
    with zipfile.ZipFile(unaligned_apk, "a") as zf:
        zf.write(dex_file, "classes.dex", compress_type=zipfile.ZIP_DEFLATED)
        # Native .so libs stored uncompressed for fast direct dlopen / zero-copy page alignment
        zf.write(stage_jni / "libzstd.so", "lib/arm64-v8a/libzstd.so", compress_type=zipfile.ZIP_STORED)
        zf.write(stage_jni / "libow_bootstrap.so", "lib/arm64-v8a/libow_bootstrap.so", compress_type=zipfile.ZIP_STORED)
        # Strictly ZIP_STORED (-0) for zero-copy mmap extraction inside libow_bootstrap.so
        zf.write(bootstrap_src, "assets/env/bootstrap/bootstrap.tar.zst", compress_type=zipfile.ZIP_STORED)
        zf.write(staged_core, "assets/core-archive/openclaw-core.tar.zst", compress_type=zipfile.ZIP_STORED)

    # [9/12] zipalign (-p 4 -> page-aligns uncompressed .so and .tar.zst)
    aligned_apk = build_dir / "aligned.apk"
    log("[9/12] zipalign -f -p 4")
    subprocess.check_call([zipalign, "-f", "-p", "4", str(unaligned_apk), str(aligned_apk)])

    # [10/12] apksigner sign (PRODUCTION RSA-4096 v1 + v2 + v3)
    log("[10/12] apksigner sign (v1 + v2 + v3)")
    ks_path = None
    ks_alias = None
    ks_store_pass = None
    ks_key_pass = None

    if not dev_mode:
        ks_env_candidates = [
            os.environ.get("OW_RELEASE_KEYSTORE_ENV"),
            str(PROJECT.parent / ".openclaw-keystore" / "keystore.env"),
            str(pathlib.Path.home() / ".config" / "openclaw-keystore" / "keystore.env"),
        ]
        for cand in ks_env_candidates:
            if cand and pathlib.Path(cand).is_file():
                rel_env = parse_env_file(pathlib.Path(cand))
                ks_path = rel_env.get("OW_RELEASE_KEYSTORE")
                ks_alias = rel_env.get("OW_RELEASE_KEY_ALIAS", "openclaw_release")
                ks_store_pass = rel_env.get("OW_RELEASE_STORE_PASS", "")
                ks_key_pass = rel_env.get("OW_RELEASE_KEY_PASS", ks_store_pass)
                break
        if not ks_path or not pathlib.Path(ks_path).is_file():
            die("Production release keystore not found! Expected ../.openclaw-keystore/keystore.env")
        log(f"  Signing RELEASE APK with dedicated PRODUCTION RSA-4096 keystore ({ks_alias})")
    else:
        ks_path = str(pathlib.Path.home() / ".android" / "debug.keystore")
        ks_alias = "androiddebugkey"
        ks_store_pass = "android"
        ks_key_pass = "android"
        if not pathlib.Path(ks_path).is_file():
            pathlib.Path(ks_path).parent.mkdir(parents=True, exist_ok=True)
            subprocess.check_call([
                "keytool", "-genkeypair", "-keystore", ks_path, "-storetype", "PKCS12",
                "-alias", ks_alias, "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
                "-storepass", ks_store_pass, "-keypass", ks_key_pass,
                "-dname", "CN=Local Dev Build, O=OpenClawAndroid",
            ])
        log(f"  Signing DEV APK with debug keystore ({ks_alias})")

    subprocess.check_call([
        apksigner, "sign",
        "--min-sdk-version", "21",
        "--v1-signing-enabled", "true",
        "--v2-signing-enabled", "true",
        "--v3-signing-enabled", "true",
        "--ks", ks_path,
        "--ks-key-alias", ks_alias,
        "--ks-pass", f"pass:{ks_store_pass}",
        "--key-pass", f"pass:{ks_key_pass}",
        "--out", str(out_apk),
        str(aligned_apk),
    ])

    # [11/12] Cryptographic & payload integrity verification
    log("[11/12] apksigner verify + native ARM64 & Zstd payload verification")
    cert_info = subprocess.check_output(
        [apksigner, "verify", "--min-sdk-version", "21", "--verbose", "--print-certs", str(out_apk)],
        text=True,
    )
    print(cert_info)
    for req_line in (
        "Verified using v1 scheme (JAR signing): true",
        "Verified using v2 scheme (APK Signature Scheme v2): true",
        "Verified using v3 scheme (APK Signature Scheme v3): true",
    ):
        if req_line not in cert_info:
            die(f"Signature verification missing: {req_line}")
    if not dev_mode and "O=OpenClaw Android" not in cert_info:
        die("RELEASE APK is NOT signed with dedicated O=OpenClaw Android production certificate!")

    required_apk_entries = [
        "AndroidManifest.xml",
        "classes.dex",
        "resources.arsc",
        "lib/arm64-v8a/libzstd.so",
        "lib/arm64-v8a/libow_bootstrap.so",
        "assets/core-archive/openclaw-core.tar.zst",
        "assets/runtime/bin/openclaw-host",
        "assets/runtime/bin/openclaw",
        "assets/runtime/bin/node",
        "assets/runtime/bin/rish",
        "assets/runtime/bin/rish_shizuku.dex",
        "assets/runtime/bin/xdg-open",
        "assets/runtime/bin/chrome",
        "assets/runtime/certs/ca-certificates.crt",
        "assets/runtime/seed/AGENTS.md",
        "assets/runtime/manifest.json",
        "assets/web/__ow_android_boot.js",
        "assets/web/__ow_plugins_catalog.json",
        "assets/web/openclaw-icon.png",
        "assets/env/bootstrap/bootstrap.tar.zst",
        "assets/env/overlay/bin/ow-box",
        "assets/env/overlay/bin/rg",
        "assets/env/overlay/lib/libpcre2-8.so",
    ]
    ZSTD_MAGIC = b"\x28\xb5\x2f\xfd"
    with zipfile.ZipFile(out_apk, "r") as z:
        names = set(z.namelist())
        missing = [r for r in required_apk_entries if r not in names]
        if missing:
            die(f"Missing required APK entries: {missing}")
        for so_name in ("lib/arm64-v8a/libzstd.so", "lib/arm64-v8a/libow_bootstrap.so"):
            hdr = z.read(so_name)[:64]
            if hdr[:4] != b"\x7fELF" or hdr[4] != 2 or hdr[18] != 0xB7:
                die(f"{so_name} is not ELF64 AArch64")
        for zname in ("assets/env/bootstrap/bootstrap.tar.zst", "assets/core-archive/openclaw-core.tar.zst"):
            info = z.getinfo(zname)
            if info.compress_type != zipfile.ZIP_STORED:
                die(f"{zname} must be ZIP_STORED (got {info.compress_type})")
            with z.open(zname) as zf:
                if zf.read(4) != ZSTD_MAGIC:
                    die(f"{zname} missing Zstd magic")
        # Verify core_archive_sha256 matches manifest.json
        h = hashlib.sha256()
        with z.open("assets/core-archive/openclaw-core.tar.zst") as cf:
            for chunk in iter(lambda: cf.read(1 << 20), b""):
                h.update(chunk)
        mf = json.loads(z.read("assets/runtime/manifest.json").decode("utf-8"))
        if h.hexdigest() != mf.get("core_archive_sha256"):
            die("core_archive_sha256 mismatch inside APK!")
        for rel in ("bin/openclaw-host", "bin/openclaw", "bin/node", "bin/rish", "certs/ca-certificates.crt", "seed/AGENTS.md"):
            if hashlib.sha256(z.read("assets/runtime/" + rel)).hexdigest() != mf["files"].get(rel):
                die(f"runtime/{rel} SHA-256 mismatch!")

    # [12/12] Cleanup intermediate scratch
    for rel in ("staging", "gen", "obj", "dex", "apk", "res", "AndroidManifest.xml", "unaligned.apk", "aligned.apk"):
        target = build_dir / rel
        if target.is_dir():
            shutil.rmtree(target)
        elif target.exists():
            target.unlink()

    sz_mb = out_apk.stat().st_size / 1048576.0
    apk_sha = sha256_file(out_apk)
    log(f"[12/12] BUILD OK -> {out_apk} ({sz_mb:.2f} MB) in {time.time() - t0:.1f}s")
    log(f"        APK SHA-256: {apk_sha}")


if __name__ == "__main__":
    main()
