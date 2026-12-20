#!/usr/bin/env python3
"""Generate import manifests after the upstream import (runs in CI on the runner).

Outputs:
  manifests/vendor-index.json      per-file SHA-256 of every vendored file
  manifests/binaries-manifest.json pinned binary payloads (path, bytes, sha256,
                                   git blob SHA-1, immutable pinned URL)
  manifests/import-state.json      which upstream commit each app was imported at

Fails closed if an app directory is missing or a pin cannot be resolved.
"""
import hashlib, json, os, subprocess, sys, datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPOS = ["openclaw-android", "kilo-android", "opencode-android", "zcode-android", "antigravity-android"]
RELEASE_PINS = {
    "openclaw-android": {"tag": "v2026.12.1-r1", "published": "2026-12-03T04:09:03Z"},
    "kilo-android": {"tag": "v1.0.0-r2", "published": "2026-12-06T12:11:22Z"},
    "opencode-android": {"tag": "v2.6.4-r1", "published": "2026-12-18T14:01:27Z"},
    "zcode-android": {"tag": "v4.2.0-r1", "published": "2026-12-09T02:02:04Z"},
    "antigravity-android": {"tag": "v2.42.0", "published": "2026-12-18T23:07:01Z"},
}

def classify(path):
    try:
        with open(path, "rb") as fh:
            chunk = fh.read(8192)
        if b"\x00" in chunk:
            return "binary"
    except OSError:
        return "binary"
    try:
        with open(path, "rb") as fh:
            fh.read().decode("utf-8", "strict")
        return "text"
    except (UnicodeDecodeError, OSError):
        return "binary"

def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for blk in iter(lambda: fh.read(1 << 20), b""):
            h.update(blk)
    return h.hexdigest()

def blob_sha(path):
    return subprocess.run(["git", "hash-object", path], capture_output=True, text=True).stdout.strip()

def main():
    pins = json.load(open(os.path.join(ROOT, "manifests", "upstream-pins.json")))["pins"]
    vendor_index, binaries, state = {}, {}, {}
    for slug in REPOS:
        base = os.path.join(ROOT, "agents", slug)
        if not os.path.isdir(base):
            sys.exit(f"FATAL: agents/{slug} missing - import before generating manifests")
        pin = pins[slug]["pinned_commit"]
        text_hashes, bin_entries = {}, []
        for dirpath, dirnames, files in os.walk(base):
            dirnames[:] = [d for d in dirnames if d not in (".git", "__pycache__")]
            for name in files:
                p = os.path.join(dirpath, name)
                rel = os.path.relpath(p, base)
                h = sha256(p)
                text_hashes[rel] = h
                if classify(p) == "binary":
                    bin_entries.append({
                        "path": rel,
                        "bytes": os.path.getsize(p),
                        "sha256": h,
                        "git_blob_sha1": blob_sha(p),
                        "pinned_url": f"{pins[slug]['raw_base']}/{rel}",
                    })
        vendor_index[slug] = {"count": len(text_hashes), "hashes": text_hashes}
        binaries[slug] = {"pinned_commit": pin, "count": len(bin_entries), "files": bin_entries}
        state[slug] = {
            "imported_commit": pin,
            "release_pin": RELEASE_PINS[slug],
            "imported_at_utc": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "files_total": len(text_hashes),
            "binaries": len(bin_entries),
        }
        print(f"{slug}: {len(text_hashes)} files indexed, {len(bin_entries)} binaries pinned @ {pin[:12]}")
    os.makedirs(os.path.join(ROOT, "manifests"), exist_ok=True)
    json.dump({"schema": "androidagents.vendor-index/1", "text": vendor_index},
              open(os.path.join(ROOT, "manifests", "vendor-index.json"), "w"), indent=2, sort_keys=True)
    json.dump({"schema": "androidagents.binaries-manifest/1", "repos": binaries},
              open(os.path.join(ROOT, "manifests", "binaries-manifest.json"), "w"), indent=2, sort_keys=True)
    json.dump({"schema": "androidagents.import-state/1", "state": state},
              open(os.path.join(ROOT, "manifests", "import-state.json"), "w"), indent=2, sort_keys=True)
    print("import manifests generated")

if __name__ == "__main__":
    main()
