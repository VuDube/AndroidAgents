#!/usr/bin/env python3
"""verify_shipped_apk.py - fail-closed shipped-APK launch gate.

Verifies the ONE property that decides whether an APK can launch at all:
every component class declared in the binary AndroidManifest (activities,
activity aliases + targets, services, receivers, providers, and the custom
Application class) must exist as a class descriptor in the shipped dex files.
A missing component class is a guaranteed ClassNotFoundException at process
start (this exact defect made the Kilo dev APK unlaunchable - see
tools/fix_kilo_dev_package.py).

Pure Python (no third-party dependencies, no network) so it can gate CI.
Parses: binary AndroidManifest (AXML), classes*.dex string tables.

Usage: verify_shipped_apk.py <file.apk> [more.apk ...]
Exit 0 = all APKs pass; exit 1 = any violation.
"""
import re
import struct
import sys
import zipfile

RES_STRING_POOL_TYPE = 0x0001
RES_XML_START_ELEMENT_TYPE = 0x0102
UTF8_FLAG = 0x100


def _utf8_len(data, p):
    n = data[p]
    p += 1
    if n & 0x80:
        n = ((n & 0x7F) << 8) | data[p]
        p += 1
    return n, p


def parse_string_pool(data, off):
    """Return list of strings from a ResStringPool chunk at `off`."""
    _type, hdr_size, _size = struct.unpack_from("<HHI", data, off)
    (string_count, _style_count, flags, strings_start, _styles_start) = struct.unpack_from(
        "<IIIII", data, off + 8
    )
    utf8 = bool(flags & UTF8_FLAG)
    offsets = struct.unpack_from("<%dI" % string_count, data, off + hdr_size)
    base = off + strings_start
    strings = []
    for so in offsets:
        p = base + so
        if utf8:
            _chars, p = _utf8_len(data, p)
            blen, p = _utf8_len(data, p)
            strings.append(data[p : p + blen].decode("utf-8", errors="replace"))
        else:
            n = struct.unpack_from("<H", data, p)[0]
            p += 2
            if n & 0x8000:
                n2 = struct.unpack_from("<H", data, p)[0]
                p += 2
                n = ((n & 0x7FFF) << 16) | n2
            strings.append(data[p : p + n * 2].decode("utf-16-le", errors="replace"))
    return strings


def parse_axml(data):
    """Extract package, versionCode/versionName, application class and every
    declared component class from a binary AndroidManifest."""
    _type, hdr_size, _size = struct.unpack_from("<HHI", data, 0)
    off = hdr_size
    strings = None
    out = {
        "package": None,
        "versionCode": None,
        "versionName": None,
        "application": None,
        "components": [],  # (tag, class)
    }
    while off + 8 <= len(data):
        ctype, _chsize, csize = struct.unpack_from("<HHI", data, off)
        if csize == 0:
            break
        if ctype == RES_STRING_POOL_TYPE:
            strings = parse_string_pool(data, off)
        elif ctype == RES_XML_START_ELEMENT_TYPE and strings is not None:
            _ns, name_idx = struct.unpack_from("<iI", data, off + 16)
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", data, off + 24)
            if name_idx >= len(strings):
                off += csize
                continue
            tag = strings[name_idx]
            for i in range(attr_count):
                a_off = off + 16 + attr_start + i * attr_size
                _ans, aname, _raw = struct.unpack_from("<iIi", data, a_off)
                _vsize, _res0, dtype, vdata = struct.unpack_from("<HBBi", data, a_off + 12)
                if aname >= len(strings):
                    continue
                aname_s = strings[aname]
                if dtype == 3:      # STRING -> string pool index
                    val = strings[vdata] if 0 <= vdata < len(strings) else None
                elif dtype == 0x10:  # INT_DEC
                    val = vdata
                elif dtype == 0x11:  # INT_HEX
                    val = hex(vdata & 0xFFFFFFFF)
                elif dtype == 0x12:  # BOOLEAN
                    val = bool(vdata)
                else:
                    val = vdata
                if tag == "manifest":
                    if aname_s == "package":
                        out["package"] = val
                    elif aname_s == "versionCode" and isinstance(val, int):
                        out["versionCode"] = val
                    elif aname_s == "versionName" and isinstance(val, str):
                        out["versionName"] = val
                elif tag == "application":
                    if aname_s == "name" and isinstance(val, str) and val:
                        out["application"] = val
                elif tag in ("activity", "activity-alias", "service", "receiver", "provider"):
                    if aname_s == "name" and isinstance(val, str) and val:
                        out["components"].append((tag, val))
                    if tag == "activity-alias" and aname_s == "targetActivity" and isinstance(val, str):
                        out["components"].append(("activity-alias-target", val))
        off += csize
    return out


def dex_class_descriptors(zf):
    names = set()
    for entry in zf.namelist():
        if re.fullmatch(r"classes[0-9]*\.dex", entry):
            d = zf.read(entry)
            for m in re.finditer(rb"L[A-Za-z0-9_/$]+;", d):
                names.add(m.group(0).decode("ascii", errors="replace"))
    return names


def to_descriptor(cls):
    return "L" + cls.replace(".", "/") + ";"


def verify_apk(path):
    zf = zipfile.ZipFile(path)
    axml = parse_axml(zf.read("AndroidManifest.xml"))
    dexes = dex_class_descriptors(zf)
    pkg = axml["package"]
    if not pkg:
        print(f"[verify_shipped_apk] FATAL: {path}: could not parse manifest package")
        return False
    print(f"== {path}")
    print(
        f"   package={pkg} versionCode={axml['versionCode']} versionName={axml['versionName']} "
        f"dex_classes={len(dexes)}"
    )
    missing = []

    def check(kind, cls):
        full = cls if not cls.startswith(".") else pkg + cls
        if "." not in cls and not cls.startswith("."):
            full = pkg + "." + cls
        ok = to_descriptor(full) in dexes
        print(f"   [{kind:22}] {'OK ' if ok else 'MISSING'}  {full}")
        if not ok:
            missing.append(full)

    for kind, cls in axml["components"]:
        check(kind, cls)
    if axml["application"]:
        check("application", axml["application"])

    if missing:
        print(f"   VERDICT: FAIL - {len(missing)} manifest class(es) absent from dex -> guaranteed launch crash")
        return False
    print("   VERDICT: PASS - all manifest classes resolve in dex")
    return True


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    ok = True
    for path in argv[1:]:
        ok = verify_apk(path) and ok
    if not ok:
        sys.stderr.write("[verify_shipped_apk] GATE FAILED\n")
        return 1
    print("[verify_shipped_apk] all APKs passed the launch gate")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
