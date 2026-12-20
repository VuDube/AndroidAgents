#!/usr/bin/env bash
#
# verify-tree.sh - verify the integrity of the unified tree.
#
# Checks:
#   1. Core manifests parse (upstream-pins, apps, scan-allowlist).
#   2. Scan allowlist entries match the CURRENT file hashes (any change voids the entry).
#   3. Vendored text files exist exactly as recorded at vendor time
#      (manifests/vendor-index.json carries per-file SHA-256).
#   4. --with-binaries: also require all pinned binaries present with matching
#      hashes (run tools/bootstrap-binaries.sh first).
#
# PENDING-VENDOR state: governance layer live, sources not yet imported
# (no agents/ files, no vendor-index.json, no binaries-manifest.json) -> PASS
# with notice. Any inconsistent combination fails closed.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"
WITH_BINARIES=0
[ "${1:-}" = "--with-binaries" ] && WITH_BINARIES=1

python3 - "$REPO_ROOT" "$WITH_BINARIES" <<'PY'
import hashlib, json, os, sys

root = sys.argv[1]
with_binaries = sys.argv[2] == "1"

def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for blk in iter(lambda: fh.read(1 << 20), b""):
            h.update(blk)
    return h.hexdigest()

fail = []

for m in ("upstream-pins.json", "apps.json", "scan-allowlist.json"):
    p = os.path.join(root, "manifests", m)
    if not os.path.isfile(p):
        fail.append(f"missing manifest: {m}")
        continue
    try:
        json.load(open(p))
    except Exception as e:
        fail.append(f"invalid JSON in {m}: {e}")

vi_path = os.path.join(root, "manifests", "vendor-index.json")
bm_path = os.path.join(root, "manifests", "binaries-manifest.json")
agents_root = os.path.join(root, "agents")
has_sources = os.path.isdir(agents_root) and any(
    os.path.isfile(os.path.join(dp, f)) for dp, _, fs in os.walk(agents_root) for f in fs)

if not has_sources and not os.path.isfile(vi_path):
    if fail:
        print("\nverify-tree: FAIL (pending state itself is inconsistent)")
        for f in fail:
            print("  -", f)
        sys.exit(1)
    print("verify-tree: PENDING-VENDOR state (governance layer live; source import pending) - PASS with notice")
    sys.exit(0)

# Vendor mode: generated manifests are mandatory.
if not os.path.isfile(vi_path):
    fail.append("manifests/vendor-index.json missing while agents/ content exists - inconsistent state")
if not os.path.isfile(bm_path):
    fail.append("manifests/binaries-manifest.json missing while agents/ content exists - inconsistent state")

if not fail:
    bins = json.load(open(bm_path))["repos"]
    allow = json.load(open(os.path.join(root, "manifests", "scan-allowlist.json")))["entries"]
    index = json.load(open(vi_path))

    for e in allow:
        p = os.path.join(root, e["path"])
        if not os.path.isfile(p):
            fail.append(f"allowlisted file missing: {e['path']}")
            continue
        if sha256(p) != e["file_sha256"]:
            fail.append(f"allowlisted file CHANGED (re-review required): {e['path']}")

    for slug, rec in index["text"].items():
        for rel, want in rec["hashes"].items():
            p = os.path.join(root, "agents", slug, rel)
            if not os.path.isfile(p):
                fail.append(f"vendored text file missing: {slug}/{rel}")
            elif sha256(p) != want:
                fail.append(f"vendored text file MODIFIED vs pin: {slug}/{rel}")
        if rec["count"] != len(rec["hashes"]):
            fail.append(f"manifest count mismatch for {slug}")

    for slug, entry in bins.items():
        present = missing = 0
        for f in entry["files"]:
            p = os.path.join(root, "agents", slug, f["path"])
            if os.path.isfile(p) and sha256(p) == f["sha256"]:
                present += 1
            else:
                missing += 1
        if with_binaries and missing:
            fail.append(f"{slug}: {missing} pinned binaries missing/unverified (run tools/bootstrap-binaries.sh)")
        print(f"   {slug}: binaries present+verified={present}/{entry['count']}")

if fail:
    print("\nverify-tree: FAIL")
    for f in fail:
        print("  -", f)
    sys.exit(1)
print("verify-tree: PASS")
PY
