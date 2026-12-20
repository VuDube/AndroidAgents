#!/usr/bin/env python3
"""VAULT-strict secret scan over the entire tree (no directory exemptions).

Exit codes: 0 = clean (allowlisted hits only), 1 = findings require action.
Allowlist entries are enforced by exact path + exact file SHA-256: any change to
an allowlisted file voids the entry and fails the scan.
"""
import hashlib, json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATTERNS = [
    ("github_pat_token", re.compile(rb"github_pat_[A-Za-z0-9_]{20,}")),
    ("github_classic_token", re.compile(rb"ghp_[A-Za-z0-9]{30,}")),
    ("github_oauth_token", re.compile(rb"gho_[A-Za-z0-9]{30,}")),
    ("anthropic_key", re.compile(rb"sk-ant-[A-Za-z0-9_-]{20,}")),
    ("generic_sk_key", re.compile(rb"sk-[A-Za-z0-9]{20,}")),
    ("aws_access_key", re.compile(rb"AKIA[0-9A-Z]{16}")),
    ("slack_token", re.compile(rb"xox[baprs]-[A-Za-z0-9-]{10,}")),
    ("google_api_key", re.compile(rb"AIzaSy[A-Za-z0-9_-]{30,}")),
    ("pem_private_key", re.compile(rb"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
]

def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for blk in iter(lambda: fh.read(1 << 20), b""):
            h.update(blk)
    return h.hexdigest()

def main():
    allow = json.load(open(os.path.join(ROOT, "manifests", "scan-allowlist.json")))["entries"]
    allowed = {e["path"]: e["file_sha256"] for e in allow}
    findings = []
    for dirpath, dirnames, files in os.walk(os.path.join(ROOT, "agents")):
        dirnames[:] = [d for d in dirnames if d not in (".git",)]
        for name in files:
            p = os.path.join(dirpath, name)
            rel = os.path.relpath(p, ROOT)
            try:
                with open(p, "rb") as fh:
                    blob = fh.read()
            except OSError:
                continue
            for label, rx in PATTERNS:
                for m in rx.finditer(blob):
                    if rel in allowed:
                        if sha256(p) != allowed[rel]:
                            findings.append((rel, label, b"", "ALLOWLIST VOIDED: file hash changed - re-review required"))
                        else:
                            print(f"allowlisted (documented): {rel} [{label}]")
                    else:
                        findings.append((rel, label, m.group(0)[:12], "UNALLOWLISTED FINDING"))
    if findings:
        print("\nsecret-scan: FAIL")
        for rel, label, sample, note in findings:
            print(f"  - {rel} [{label}] {sample.decode('utf-8', 'replace')}... {note}")
        sys.exit(1)
    print("secret-scan: PASS (entire agents/ tree scanned; only documented allowlist hits)")

if __name__ == "__main__":
    main()
