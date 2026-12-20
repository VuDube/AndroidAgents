#!/usr/bin/env bash
#
# 01-stage-core.sh - stage & verify OpenClaw ARM64 core archive (openclaw-core.tar.zst).
#

log "[1/12] stage & verify OpenClaw ARM64 core archive (.tar.zst)"
if [ ! -f "$CORE_SRC" ]; then
    shopt -s nullglob
    _parts=( "${CORE_SRC}".part-* )
    shopt -u nullglob
    [ "${#_parts[@]}" -gt 0 ] \
        || die "OpenClaw core archive not found: $CORE_SRC (and no .part-* chunks found)"
    log "  reassembling $(basename "$CORE_SRC") from ${#_parts[@]} repository chunks..."
    cat "${_parts[@]}" > "${CORE_SRC}.tmp"
    mv -f "${CORE_SRC}.tmp" "$CORE_SRC"
fi
if [ -f "${CORE_SRC}.sha256" ]; then
    _exp_sha="$(awk '{print $1}' "${CORE_SRC}.sha256")"
    _act_sha="$(sha256sum "$CORE_SRC" | awk '{print $1}')"
    [ "$_exp_sha" = "$_act_sha" ] \
        || die "$(basename "$CORE_SRC") SHA-256 mismatch: expected $_exp_sha, got $_act_sha"
fi
unset _parts _exp_sha _act_sha
[ -f "$CORE_SRC" ] || die "OpenClaw core archive not found: $CORE_SRC"
zstd -q -t "$CORE_SRC" || die "OpenClaw core archive failed Zstandard integrity check: $CORE_SRC"

cp -f "$CORE_SRC" "$STAGED_CORE"

if [ "$DEV_MODE" -eq 1 ] && [ "${#PKG}" -eq "${#PKG_DEV}" ]; then
    log "  --dev: rewriting 10-byte prefix $PKG -> $PKG_DEV inside openclaw-core.tar.zst"
    python3 - "$STAGED_CORE" "$PKG" "$PKG_DEV" <<'PY'
import io, os, subprocess, sys, tarfile

tzst, src_pkg, dst_pkg = sys.argv[1], sys.argv[2].encode(), sys.argv[3].encode()
assert len(src_pkg) == len(dst_pkg)
tmp_tzst = tzst + ".devtmp"

dec = subprocess.Popen(["zstd", "-dc", tzst], stdout=subprocess.PIPE)
enc = subprocess.Popen(["zstd", "-10", "-T0", "-f", "-o", tmp_tzst], stdin=subprocess.PIPE)

with tarfile.open(mode="r|", fileobj=dec.stdout) as tin, tarfile.open(mode="w|", fileobj=enc.stdin, format=tarfile.PAX_FORMAT) as tout:
    for m in tin:
        if m.isfile() and (m.name.startswith("bin/") or m.name.startswith("lib/") or m.name.endswith(".so") or m.name.endswith(".node")):
            raw = tin.extractfile(m).read()
            if src_pkg in raw:
                raw = raw.replace(src_pkg, dst_pkg)
            m.size = len(raw)
            tout.addfile(m, io.BytesIO(raw))
        elif m.isfile():
            tout.addfile(m, tin.extractfile(m))
        else:
            tout.addfile(m)

enc.stdin.close()
if dec.wait() != 0 or enc.wait() != 0:
    sys.exit("zstd transcode failed during --dev rewrite")
os.replace(tmp_tzst, tzst)
PY
fi

# Verify archive contains ELF64 ARM64 node.elf, glibc loader, and OpenClaw server/web/agent bundles
python3 - "$STAGED_CORE" <<'PY'
import subprocess, sys, tarfile

tzst = sys.argv[1]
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
proc = subprocess.Popen(["zstd", "-dc", tzst], stdout=subprocess.PIPE)
try:
    with tarfile.open(mode="r|", fileobj=proc.stdout) as tf:
        for m in tf:
            if m.name in required:
                found.add(m.name)
                if m.name == "bin/node.elf":
                    hdr = tf.extractfile(m).read(64)
                    if hdr[:4] != b"\x7fELF" or hdr[4] != 2 or hdr[18] != 0xb7:
                        sys.exit("bin/node.elf is not ELF64 AArch64")
                if found == required:
                    break
finally:
    proc.terminate()
    proc.wait()
missing = required - found
if missing:
    sys.exit("openclaw-core.tar.zst missing required entries: %r" % sorted(missing))
print("  verified openclaw-core.tar.zst required entries & ELF64 AArch64 header")
PY
