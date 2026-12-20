#!/usr/bin/env python3
"""
Builds core/openclaw-core.tar.zst for OpenClaw for Android (ARM64).

Combines:
  1. Isolated glibc 2.44 + Node.js v24.22.3 LTS ARM64 runtime (bin/node.elf, lib/*)
     with exact 10-byte package prefix parity (com.ow.app)
  2. OpenClaw 2026.12.1 linux-arm64-glibc node_modules (including native .node/.so addons,
     Control UI, and worker-artifacts bundle)
  3. Reproducible OpenClaw Android Host Parity patches:
     - assertSafeTempAncestors: honor OPENCLAW_ANDROID_HOST=1 alongside process.platform==="android"
       (our isolated glibc Node reports process.platform==="linux" while running on Android's
        0771 system:system /data and /data/user/0 hierarchy)
     - @openclaw/fs-safe classifyTempWorkspaceOwner & hasTrustedAndroidTempAncestorGroup:
       enable OpenClaw's upstream Android ancestor trust model when OPENCLAW_ANDROID_HOST=1
       while keeping strict 0700 private leaf directory enforcement
     - worker-artifacts/<sha256>.tar.gz: apply identical patches to embedded workers and
       recompute the exact openclaw-worker-bundle-v1 manifest SHA-256 filename
  4. openclaw-app/android-preload.mjs: V8 compile cache flush, SELinux linkat->copyFile
     fallback, RTM_GETLINK networkInterfaces loopback fallback, $TMPDIR enforcement, and
     SELinux /proc/sys/kernel/random/boot_id + /proc/self/ns/pid fallbacks for SQLite locks.
"""

from __future__ import annotations

import concurrent.futures
import gzip
import hashlib
import io
import os
import pathlib
import re
import sys
import tarfile
import time
from compression import zstd

PROJECT = pathlib.Path(__file__).resolve().parent.parent
DEFAULT_NPM_DIR = pathlib.Path(
    os.environ.get("OPENCLAW_NPM_MODULES", str(PROJECT / ".openclaw-stage" / "node_modules"))
)
CORE_TZST = PROJECT / "core" / "openclaw-core.tar.zst"

ANDROID_PRELOAD_MJS = r'''import child_process from "node:child_process";
import fs from "node:fs";
import fsp from "node:fs/promises";
import os from "node:os";
import { enableCompileCache, flushCompileCache, syncBuiltinESMExports } from "node:module";

// 0. Ensure Android host defaults are always active (including CLI / worker invocations)
if (!process.env.OPENCLAW_ANDROID_HOST) process.env.OPENCLAW_ANDROID_HOST = "1";
if (!process.env.FS_SAFE_NATIVE_MODE) process.env.FS_SAFE_NATIVE_MODE = "off";
if (!process.env.OPENCLAW_FS_SAFE_NATIVE_MODE) process.env.OPENCLAW_FS_SAFE_NATIVE_MODE = "off";
if (!process.env.PROC_SAFE_NATIVE) process.env.PROC_SAFE_NATIVE = "off";
if (!process.env.OPENCLAW_DISABLE_BONJOUR) process.env.OPENCLAW_DISABLE_BONJOUR = "1";

// Strip glibc liblse_compat.so from LD_PRELOAD when spawning non-Node Bionic executables (/bin/sh, git, etc.)
function sanitizeChildEnv(command, options) {
  const cmdStr = typeof command === "string" ? command : "";
  if (cmdStr === process.execPath || cmdStr.endsWith("/node.elf")) {
    return options;
  }
  const baseEnv = (options && options.env) ? options.env : process.env;
  const lp = baseEnv && baseEnv.LD_PRELOAD;
  if (!lp || !String(lp).includes("liblse_compat.so")) {
    return options;
  }
  const filtered = String(lp).split(":").filter((x) => x && !x.includes("liblse_compat.so")).join(":");
  const nextEnv = { ...baseEnv };
  if (filtered) nextEnv.LD_PRELOAD = filtered;
  else delete nextEnv.LD_PRELOAD;
  return { ...(options || {}), env: nextEnv };
}

for (const fnName of ["spawn", "spawnSync", "execFile", "execFileSync"]) {
  const orig = child_process[fnName];
  if (typeof orig !== "function") continue;
  child_process[fnName] = function androidSafeChildProc(file, args, options, callback) {
    if (Array.isArray(args)) {
      if (typeof options === "function") {
        return orig.call(this, file, args, sanitizeChildEnv(file, undefined), options);
      }
      if (typeof callback === "function") {
        return orig.call(this, file, args, sanitizeChildEnv(file, options), callback);
      }
      return orig.call(this, file, args, sanitizeChildEnv(file, options));
    }
    if (typeof args === "function") {
      return orig.call(this, file, sanitizeChildEnv(file, undefined), args);
    }
    if (typeof options === "function") {
      return orig.call(this, file, sanitizeChildEnv(file, args), options);
    }
    return orig.call(this, file, sanitizeChildEnv(file, args));
  };
}

// 1. Enable & periodically flush V8 bytecode compile cache (survives Android SIGKILL / force-stop)
try {
  const cacheDir = process.env.NODE_COMPILE_CACHE;
  if (cacheDir && typeof enableCompileCache === "function") {
    enableCompileCache(cacheDir);
  }
  if (typeof flushCompileCache === "function") {
    setTimeout(() => { try { flushCompileCache(); } catch {} }, 3500).unref();
    setTimeout(() => { try { flushCompileCache(); } catch {} }, 15000).unref();
    for (const sig of ["SIGTERM", "SIGINT"]) {
      process.once(sig, () => {
        try { flushCompileCache(); } catch {}
        process.exit(0);
      });
    }
  }
} catch {}

// 2. Android SELinux app_data_file hardlink fallback (linkat -> copyFile COPYFILE_EXCL)
//    IMPORTANT: Let real EACCES/EPERM propagate to @openclaw/fs-safe callers (publishCopyStage,
//    publishFile, .fs-safe-* temp files) because @openclaw/fs-safe already implements an
//    exact-inode atomic fallback (publishThroughPlaceholder / copyPinnedSource) when link()
//    throws isHardlinkFallbackError(EACCES); faking link() with copyFile breaks inode checks!
const origPromisesLink = fsp.link.bind(fsp);
const origLink = fs.link.bind(fs);
const origLinkSync = fs.linkSync.bind(fs);
const LINK_FALLBACK_CODES = new Set(["EACCES", "EPERM", "EXDEV", "ENOSYS", "ENOTSUP"]);

function shouldPropagateHardlinkError(existingPath) {
  const p = typeof existingPath === "string" ? existingPath : String(existingPath || "");
  if (p.includes("/.fs-safe-") || p.includes("\\.fs-safe-")) return true;
  const st = new Error().stack || "";
  return st.includes("fs-safe") || st.includes("publishCopyStage") || st.includes("publishFile")
    || st.includes("publishThroughPlaceholder") || st.includes("isHardlinkFallbackError");
}

fsp.link = async function androidSafeLink(existingPath, newPath) {
  try {
    return await origPromisesLink(existingPath, newPath);
  } catch (err) {
    if (err && LINK_FALLBACK_CODES.has(err.code) && !shouldPropagateHardlinkError(existingPath)) {
      await fsp.copyFile(existingPath, newPath, fs.constants.COPYFILE_EXCL);
      return;
    }
    throw err;
  }
};

fs.link = function androidSafeLinkCb(existingPath, newPath, callback) {
  origLink(existingPath, newPath, (err) => {
    if (err && LINK_FALLBACK_CODES.has(err.code) && !shouldPropagateHardlinkError(existingPath)) {
      fs.copyFile(existingPath, newPath, fs.constants.COPYFILE_EXCL, callback);
      return;
    }
    if (typeof callback === "function") callback(err);
  });
};

fs.linkSync = function androidSafeLinkSync(existingPath, newPath) {
  try {
    return origLinkSync(existingPath, newPath);
  } catch (err) {
    if (err && LINK_FALLBACK_CODES.has(err.code) && !shouldPropagateHardlinkError(existingPath)) {
      fs.copyFileSync(existingPath, newPath, fs.constants.COPYFILE_EXCL);
      return;
    }
    throw err;
  }
};

// 3. SELinux untrusted_app fallbacks for /proc/sys/kernel/random/boot_id and /proc/self/ns/pid
//    (enables Gateway & SQLite read-only workers to verify lock ownership cleanly on Android)
const origReadFileSync = fs.readFileSync.bind(fs);
const BOOT_ID_FALLBACK = (process.env.OPENCLAW_ANDROID_BOOT_ID || "00000000-0000-4000-8000-000000000001").trim() + "\n";
fs.readFileSync = function androidSafeReadFileSync(filePath, options) {
  try {
    return origReadFileSync(filePath, options);
  } catch (err) {
    if (filePath === "/proc/sys/kernel/random/boot_id" && err && (err.code === "EACCES" || err.code === "EPERM" || err.code === "ENOENT")) {
      const enc = typeof options === "string" ? options : (options && typeof options === "object" ? options.encoding : null);
      return enc ? BOOT_ID_FALLBACK : Buffer.from(BOOT_ID_FALLBACK, "utf8");
    }
    throw err;
  }
};

const origReadlinkSync = fs.readlinkSync.bind(fs);
fs.readlinkSync = function androidSafeReadlinkSync(filePath, options) {
  try {
    return origReadlinkSync(filePath, options);
  } catch (err) {
    if (filePath === "/proc/self/ns/pid" && err && (err.code === "EACCES" || err.code === "EPERM" || err.code === "ENOENT")) {
      const val = "pid:[4026531836]";
      const enc = typeof options === "string" ? options : (options && typeof options === "object" ? options.encoding : null);
      return enc === "buffer" ? Buffer.from(val, "utf8") : val;
    }
    throw err;
  }
};

const origPromisesReadlink = fsp.readlink.bind(fsp);
fsp.readlink = async function androidSafeReadlink(filePath, options) {
  try {
    return await origPromisesReadlink(filePath, options);
  } catch (err) {
    if (filePath === "/proc/self/ns/pid" && err && (err.code === "EACCES" || err.code === "EPERM" || err.code === "ENOENT")) {
      const val = "pid:[4026531836]";
      const enc = typeof options === "string" ? options : (options && typeof options === "object" ? options.encoding : null);
      return enc === "buffer" ? Buffer.from(val, "utf8") : val;
    }
    throw err;
  }
};

// 4. Safe os.networkInterfaces() fallback on Android API 30+ where RTM_GETLINK may return EACCES
const origNetIfaces = os.networkInterfaces.bind(os);
const LOOPBACK_FALLBACK = {
  lo: [
    {
      address: "127.0.0.1",
      netmask: "255.0.0.0",
      family: "IPv4",
      mac: "00:00:00:00:00:00",
      internal: true,
      cidr: "127.0.0.1/8",
    },
  ],
};
os.networkInterfaces = function androidSafeNetworkInterfaces() {
  try {
    const res = origNetIfaces();
    if (res && typeof res === "object" && Object.keys(res).length > 0) {
      return res;
    }
    return LOOPBACK_FALLBACK;
  } catch {
    return LOOPBACK_FALLBACK;
  }
};

// 5. Ensure os.hostname() is always non-empty
const origHostname = os.hostname.bind(os);
os.hostname = function androidSafeHostname() {
  try {
    const h = origHostname();
    if (h && typeof h === "string" && h.trim().length > 0) return h.trim();
  } catch {}
  return process.env.HOSTNAME || "openclaw-android";
};

// 6. Ensure os.tmpdir() always resolves to writable Android $TMPDIR (never read-only /tmp)
const origTmpdir = os.tmpdir.bind(os);
os.tmpdir = function androidSafeTmpdir() {
  const envTmp = process.env.TMPDIR || process.env.TEMP || process.env.TMP;
  if (envTmp && envTmp.startsWith("/")) {
    return envTmp.replace(/\/+$/, "") || "/tmp";
  }
  return origTmpdir();
};

try {
  syncBuiltinESMExports();
} catch {}
'''

RE_ASSERT_SAFE_ANCESTORS = re.compile(
    r'(function assertSafeTempAncestors\([^)]*\)\s*\{[\s\S]{0,160}?if\s*\(\s*([A-Za-z_$][\w$]*)\s*===\s*([`"\'])win32\3\s*\|\|\s*\2\s*===\s*\3android\3)(\s*\))'
)
RE_CLASSIFY_OWNER = re.compile(
    r'(if\s*\(\s*)(process\.platform\s*===\s*([`"\'])android\3)(\s*&&\s*\([A-Za-z_$][\w$]*\.uid\s*===\s*(?:1000|1e3)\s*\|\|\s*[A-Za-z_$][\w$]*\.uid\s*===\s*1000n\)\s*\))'
)
RE_TRUSTED_ANDROID_GROUP = re.compile(
    r'(hasTrustedAndroidTempAncestorGroup\([^)]*\)\s*\{\s*if\s*\(\s*)(process\.platform\s*!==\s*([`"\'])android\3)(\s*\))'
)
RE_TOOLS_MANAGER_ANDROID = re.compile(
    r'(\|\|\s*)(platform\(\)\s*===\s*([`"\'])android\3)(\s*\))'
)
RE_PROC_SELF_NS_PID = re.compile(
    r'(?:[A-Za-z_$][\w$]*\.)?readlinkSync\(([`"\'])/proc/self/ns/pid\1\)'
)


def patch_openclaw_js(text: str, rel: str) -> tuple[str, dict[str, int]]:
    counts = {"assert": 0, "classify": 0, "trusted": 0, "tools": 0, "pid_ns": 0}
    if "OPENCLAW_ANDROID_HOST" not in text:
        if "assertSafeTempAncestors" in text:
            text, n = RE_ASSERT_SAFE_ANCESTORS.subn(
                r'\1||process.env.OPENCLAW_ANDROID_HOST==="1"\4', text
            )
            counts["assert"] += n

        if "android-system" in text and "1000n" in text:
            text, n = RE_CLASSIFY_OWNER.subn(
                r'\1(\2||process.env.OPENCLAW_ANDROID_HOST==="1")\4', text
            )
            counts["classify"] += n

        if "hasTrustedAndroidTempAncestorGroup" in text:
            text, n = RE_TRUSTED_ANDROID_GROUP.subn(
                r'\1\2&&process.env.OPENCLAW_ANDROID_HOST!=="1"\4', text
            )
            counts["trusted"] += n

        if "tools-manager-" in rel and "OPENCLAW_OFFLINE" in text:
            text, n = RE_TOOLS_MANAGER_ANDROID.subn(
                r'\1(\2||process.env.OPENCLAW_ANDROID_HOST==="1")\4', text
            )
            counts["tools"] += n

    if "/proc/self/ns/pid" in text and "pid:[4026531836]" not in text:
        text, n = RE_PROC_SELF_NS_PID.subn(
            lambda m: f'(()=>{{try{{return {m.group(0)}}}catch{{return"pid:[4026531836]"}}}})()',
            text,
        )
        counts["pid_ns"] += n

    return text, counts


def patch_worker_artifact_tarball(raw_gz: bytes) -> tuple[str, bytes, dict[str, int]]:
    """
    Rewrites embedded worker .mjs/.js files inside openclaw/dist/worker-artifacts/<hash>.tar.gz
    and recomputes the exact openclaw-worker-bundle-v1 manifest SHA-256 filename.
    """
    totals = {"assert": 0, "classify": 0, "trusted": 0, "tools": 0, "pid_ns": 0, "files": 0}
    entries: list[tuple[str, int, bytes, tarfile.TarInfo]] = []

    with tarfile.open(fileobj=io.BytesIO(raw_gz), mode="r|gz") as tin:
        for m in tin:
            if not m.isfile():
                continue
            data = tin.extractfile(m).read()
            rel = m.name.lstrip("./")
            if rel.endswith((".mjs", ".js", ".cjs")):
                s = data.decode("utf-8", errors="surrogateescape")
                patched, c = patch_openclaw_js(s, rel)
                if sum(c.values()) > 0:
                    data = patched.encode("utf-8", errors="surrogateescape")
                    totals["files"] += 1
                    for k, v in c.items():
                        totals[k] += v
            entries.append((rel, m.mode & 0o777, data, m))

    # Compute exact openclaw-worker-bundle-v1 manifest SHA-256
    manifest_rows = sorted(
        (rel, mode, len(data), hashlib.sha256(data).hexdigest())
        for rel, mode, data, _ in entries
    )
    h = hashlib.sha256()
    h.update(b"openclaw-worker-bundle-v1\0")
    for rel, mode, size, sha in manifest_rows:
        h.update(f"{rel}\0{mode:o}\0{size}\0{sha}\0".encode("utf-8"))
    new_hash = h.hexdigest()

    # Repack deterministic .tar.gz preserving entry paths and modes
    out_buf = io.BytesIO()
    with gzip.GzipFile(filename="", mode="wb", fileobj=out_buf, compresslevel=6, mtime=0) as gzf:
        with tarfile.open(fileobj=gzf, mode="w", format=tarfile.PAX_FORMAT) as tout:
            for rel, mode, data, orig in entries:
                ti = tarfile.TarInfo(name=rel)
                ti.size = len(data)
                ti.mode = mode
                ti.mtime = 0
                ti.uid = 0
                ti.gid = 0
                ti.uname = ""
                ti.gname = ""
                tout.addfile(ti, io.BytesIO(data))

    return f"{new_hash}.tar.gz", out_buf.getvalue(), totals


def extract_base_runtime_from_existing(tzst: pathlib.Path) -> list[tuple[tarfile.TarInfo, bytes | None]]:
    """Preserves bin/* and lib/* (Node v24.22.3 LTS + glibc 2.44) from existing core archive."""
    items: list[tuple[tarfile.TarInfo, bytes | None]] = []
    with open(tzst, "rb") as f:
        with zstd.ZstdFile(f, "rb") as zf:
            with tarfile.open(fileobj=zf, mode="r|") as tf:
                for m in tf:
                    if m.name.startswith(("bin/", "lib/")):
                        data = tf.extractfile(m).read() if m.isfile() else None
                        items.append((m, data))
    return items


def read_and_patch_file(args: tuple[pathlib.Path, str]) -> tuple[str, bytes, int, dict[str, int]]:
    abs_path, rel_nm = args
    raw = abs_path.read_bytes()
    counts = {"assert": 0, "classify": 0, "trusted": 0, "tools": 0, "pid_ns": 0}
    arc_rel = f"openclaw-app/node_modules/{rel_nm}"

    if rel_nm.endswith((".mjs", ".js", ".cjs")) and (
        rel_nm.startswith("openclaw/dist/") or rel_nm.startswith("@openclaw/fs-safe/dist/")
    ):
        s = raw.decode("utf-8", errors="surrogateescape")
        patched, counts = patch_openclaw_js(s, rel_nm)
        if sum(counts.values()) > 0:
            raw = patched.encode("utf-8", errors="surrogateescape")

    is_exec = (
        rel_nm.endswith((".so", ".node"))
        or "/bin/" in rel_nm
        or rel_nm.endswith(("/esbuild", "/openclaw.mjs"))
    )
    mode = 0o755 if is_exec else 0o644
    return arc_rel, raw, mode, counts


def main() -> None:
    t0 = time.time()
    npm_dir = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_NPM_DIR
    if not (npm_dir / "openclaw" / "openclaw.mjs").is_file():
        sys.exit(f"ERROR: openclaw not found in {npm_dir}")
    if not CORE_TZST.is_file():
        sys.exit(f"ERROR: existing {CORE_TZST} required for base Node/glibc runtime")

    print(f"[1/4] Extracting Node v24 + glibc 2.44 base from {CORE_TZST.name}...", flush=True)
    base_items = extract_base_runtime_from_existing(CORE_TZST)
    print(f"  preserved {len(base_items)} bin/ & lib/ entries", flush=True)

    print(f"[2/4] Scanning {npm_dir} & patching worker-artifacts...", flush=True)
    regular_files: list[tuple[pathlib.Path, str]] = []
    worker_tarball_path: pathlib.Path | None = None

    for root, dirs, files in os.walk(npm_dir):
        dirs.sort()
        files.sort()
        root_p = pathlib.Path(root)
        for fn in files:
            p = root_p / fn
            rel = p.relative_to(npm_dir).as_posix()
            if rel.startswith("openclaw/dist/worker-artifacts/") and rel.endswith(".tar.gz"):
                worker_tarball_path = p
                continue
            # Prune non-runtime build artifacts (.d.ts, .map, non-skill .ts) to shrink APK & speed first-boot extraction
            if fn.endswith((".d.ts", ".d.mts", ".d.cts", ".map", ".d.ts.map")):
                continue
            if fn.endswith(".ts") and "/skills/" not in rel and not rel.startswith("openclaw/skills/"):
                continue
            regular_files.append((p, rel))

    if worker_tarball_path is None:
        sys.exit("ERROR: openclaw/dist/worker-artifacts/*.tar.gz not found")

    new_wa_name, new_wa_bytes, wa_counts = patch_worker_artifact_tarball(worker_tarball_path.read_bytes())
    print(
        f"  worker-artifacts patched: {worker_tarball_path.name[:16]}... -> {new_wa_name[:16]}... "
        f"({len(new_wa_bytes)/1048576:.2f} MB, files={wa_counts['files']}, "
        f"assert={wa_counts['assert']}, classify={wa_counts['classify']}, trusted={wa_counts['trusted']}, pid_ns={wa_counts['pid_ns']})",
        flush=True,
    )
    if wa_counts["assert"] == 0 or wa_counts["classify"] == 0 or wa_counts["trusted"] == 0 or wa_counts["pid_ns"] == 0:
        sys.exit(f"ERROR: incomplete worker-artifacts patch counts: {wa_counts}")

    print(f"[3/4] Packing {len(regular_files)} node_modules files + patches into {CORE_TZST}...", flush=True)
    tmp_out = CORE_TZST.with_suffix(".zst.tmp")
    totals = {"assert": 0, "classify": 0, "trusted": 0, "tools": 0, "pid_ns": 0, "patched_files": 0}
    total_raw_bytes = 0

    with open(tmp_out, "wb") as fout:
        with zstd.ZstdFile(fout, "wb", options={
            zstd.CompressionParameter.compression_level: 11,
            zstd.CompressionParameter.nb_workers: 8,
        }) as zf:
            with tarfile.open(fileobj=zf, mode="w|", format=tarfile.PAX_FORMAT) as tf:
                # 1. Write Node + glibc base runtime
                for m, data in base_items:
                    if data is not None:
                        ti = tarfile.TarInfo(name=m.name)
                        ti.size = len(data)
                        ti.mode = m.mode
                        ti.mtime = 0
                        tf.addfile(ti, io.BytesIO(data))
                        total_raw_bytes += len(data)
                    else:
                        ti = tarfile.TarInfo(name=m.name)
                        ti.type = m.type
                        ti.linkname = m.linkname
                        ti.mode = m.mode
                        ti.mtime = 0
                        tf.addfile(ti)

                # 2. Write android-preload.mjs
                preload_bytes = ANDROID_PRELOAD_MJS.encode("utf-8")
                ti = tarfile.TarInfo(name="openclaw-app/android-preload.mjs")
                ti.size = len(preload_bytes)
                ti.mode = 0o644
                ti.mtime = 0
                tf.addfile(ti, io.BytesIO(preload_bytes))
                total_raw_bytes += len(preload_bytes)

                # 3. Write patched worker-artifacts tarball under new manifest hash name
                ti = tarfile.TarInfo(name=f"openclaw-app/node_modules/openclaw/dist/worker-artifacts/{new_wa_name}")
                ti.size = len(new_wa_bytes)
                ti.mode = 0o644
                ti.mtime = 0
                tf.addfile(ti, io.BytesIO(new_wa_bytes))
                total_raw_bytes += len(new_wa_bytes)

                # 4. Read, patch & stream node_modules in parallel 1000-file batches
                BATCH = 1000
                with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
                    for start in range(0, len(regular_files), BATCH):
                        batch = regular_files[start:start + BATCH]
                        for arc_rel, raw, mode, c in pool.map(read_and_patch_file, batch):
                            if sum(c.values()) > 0:
                                totals["patched_files"] += 1
                                for k, v in c.items():
                                    totals[k] += v
                            ti = tarfile.TarInfo(name=arc_rel)
                            ti.size = len(raw)
                            ti.mode = mode
                            ti.mtime = 0
                            tf.addfile(ti, io.BytesIO(raw))
                            total_raw_bytes += len(raw)
                        done = min(start + BATCH, len(regular_files))
                        if done % 5000 == 0 or done == len(regular_files):
                            print(f"  packed {done}/{len(regular_files)} files ({time.time()-t0:.1f}s)", flush=True)

    print(
        f"[4/4] Patch summary (node_modules): files={totals['patched_files']}, "
        f"assert={totals['assert']}, classify={totals['classify']}, trusted={totals['trusted']}, "
        f"tools={totals['tools']}, pid_ns={totals['pid_ns']}",
        flush=True,
    )
    if totals["assert"] < 30 or totals["classify"] < 3 or totals["trusted"] < 3 or totals["pid_ns"] < 20:
        tmp_out.unlink(missing_ok=True)
        sys.exit(f"ERROR: unexpected patch counts (expected >=30 assert, >=3 classify, >=3 trusted, >=20 pid_ns): {totals}")

    os.replace(tmp_out, CORE_TZST)
    sz = CORE_TZST.stat().st_size
    print(
        f"OK: {CORE_TZST} ({sz/1048576:.2f} MB zst from {total_raw_bytes/1048576:.2f} MB) in {time.time()-t0:.1f}s",
        flush=True,
    )


if __name__ == "__main__":
    main()
