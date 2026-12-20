#!/usr/bin/env bash
#
# bootstrap-binaries.sh - deterministic, fail-closed restore of every pinned binary
# payload listed in manifests/binaries-manifest.json.
#
# Usage:
#   tools/bootstrap-binaries.sh <app-slug>|all
#
# Every file is downloaded from its immutable pinned upstream commit URL and
# verified against its recorded SHA-256 BEFORE being written into the tree.
# Files already present with matching hashes are skipped. Any mismatch aborts
# with a non-zero exit and the offending path.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MANIFEST="$REPO_ROOT/manifests/binaries-manifest.json"
[ -f "$MANIFEST" ] || { echo "FATAL: $MANIFEST not found" >&2; exit 2; }
command -v python3 >/dev/null || { echo "FATAL: python3 required" >&2; exit 2; }

APP="${1:-all}"
case "$APP" in
    openclaw-android|kilo-android|opencode-android|zcode-android|antigravity-android|all) ;;
    *) echo "FATAL: unknown app slug '$APP'" >&2; exit 2 ;;
esac

python3 - "$REPO_ROOT" "$MANIFEST" "$APP" <<'PY'
import hashlib, json, os, sys, urllib.request

repo_root, manifest_path, app = sys.argv[1], sys.argv[2], sys.argv[3]
data = json.load(open(manifest_path))["repos"]
targets = list(data) if app == "all" else [app]

for slug in targets:
    entry = data[slug]
    pin = entry["pinned_commit"]
    print(f"== {slug}: restoring {entry['count']} pinned binaries (commit {pin[:12]}) ==")
    for f in entry["files"]:
        rel, url, want, size = f["path"], f["pinned_url"], f["sha256"], f["bytes"]
        dest = os.path.join(repo_root, "agents", slug, rel)
        if os.path.exists(dest):
            h = hashlib.sha256()
            with open(dest, "rb") as fh:
                for blk in iter(lambda: fh.read(1 << 20), b""):
                    h.update(blk)
            if h.hexdigest() == want:
                continue
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        tmp = dest + ".part"
        with urllib.request.urlopen(url, timeout=120) as resp, open(tmp, "wb") as out:
            total = 0
            while True:
                blk = resp.read(1 << 20)
                if not blk:
                    break
                out.write(blk)
                total += len(blk)
        if total != size:
            os.unlink(tmp)
            sys.exit(f"FATAL: size mismatch for {slug}/{rel}: got {total}, want {size}")
        h = hashlib.sha256()
        with open(tmp, "rb") as fh:
            for blk in iter(lambda: fh.read(1 << 20), b""):
                h.update(blk)
        if h.hexdigest() != want:
            os.unlink(tmp)
            sys.exit(f"FATAL: sha256 mismatch for {slug}/{rel}: got {h.hexdigest()}, want {want}")
        os.replace(tmp, dest)
        print(f"   restored {rel} ({size} bytes, sha256 OK)")
print("bootstrap-binaries: all pinned binaries present and verified")
PY
