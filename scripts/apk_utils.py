"""APK identity and entry validation. Only the Python standard library is required."""
import copy
import hashlib
import re
import struct
import zipfile
from pathlib import Path


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def signature_entry(name):
    return bool(re.fullmatch(r"META-INF/(?:MANIFEST\.MF|[^/]+\.(?:SF|RSA|DSA|EC))", name, re.I))


def dex_classes(data):
    if not data.startswith(b"dex\n"):
        raise ValueError("Invalid DEX magic")
    string_count, string_offset = struct.unpack_from("<II", data, 56)
    type_count, type_offset = struct.unpack_from("<II", data, 64)
    class_count, class_offset = struct.unpack_from("<II", data, 96)
    strings = []
    for i in range(string_count):
        pos = struct.unpack_from("<I", data, string_offset + 4 * i)[0]
        while data[pos] & 0x80:
            pos += 1
        pos += 1
        strings.append(data[pos:data.index(b"\0", pos)].decode("utf-8", "replace"))
    types = [strings[struct.unpack_from("<I", data, type_offset + i * 4)[0]] for i in range(type_count)]
    return [types[struct.unpack_from("<I", data, class_offset + i * 32)[0]] for i in range(class_count)]


def inspect_entries(path):
    entries, owners = {}, {}
    with zipfile.ZipFile(path) as archive:
        if len(archive.namelist()) != len(set(archive.namelist())):
            raise ValueError("Duplicate ZIP entries")
        for item in archive.infolist():
            data = archive.read(item)
            entries[item.filename] = {"sha256": sha256(data), "size": len(data), "compression": item.compress_type}
            if re.fullmatch(r"classes(?:[2-9][0-9]*)?\.dex", item.filename):
                for name in dex_classes(data):
                    if name in owners:
                        raise ValueError(f"Duplicate class {name}: {owners[name]} and {item.filename}")
                    owners[name] = item.filename
    return entries, owners


def replace_dex(base, output, replacements, additions=None):
    """Preserve payloads, ZIP metadata and compression method; regenerate alignment/signatures later."""
    with zipfile.ZipFile(base) as source, zipfile.ZipFile(output, "w") as target:
        target.comment = source.comment
        names = set(source.namelist())
        if not set(replacements).issubset(names):
            raise ValueError("Replacement ZIP entry is absent from input")
        additions = additions or {}
        if set(additions) & names:
            raise ValueError("Added ZIP entry overlaps input")
        for entry in source.infolist():
            if signature_entry(entry.filename):
                continue
            info = copy.copy(entry)
            target.writestr(info, replacements.get(entry.filename, source.read(entry)))
        for name, data in sorted(additions.items()):
            if name.startswith("/") or ".." in name.split("/"):
                raise ValueError("Unsafe ZIP addition path")
            info = zipfile.ZipInfo(name, (2026, 10, 16, 0, 0, 0))
            info.compress_type = zipfile.ZIP_STORED if name.endswith((".so", ".onnx")) else zipfile.ZIP_DEFLATED
            target.writestr(info, data)


def compare_entries(before, after, allowed, additions=None):
    old, _ = inspect_entries(before)
    new, owners = inspect_entries(after)
    old = {n: v for n, v in old.items() if not signature_entry(n)}
    new = {n: v for n, v in new.items() if not signature_entry(n)}
    additions = additions or {}
    if set(new) - set(old) != set(additions) or set(old) - set(new):
        raise ValueError(f"Unexpected ZIP entry changes: {old.keys() ^ new.keys()}")
    for name, expected in additions.items():
        if new[name]["sha256"] != expected: raise ValueError("Added ZIP entry hash mismatch: " + name)
        if name.endswith(".so") and new[name]["compression"] != zipfile.ZIP_STORED: raise ValueError("New native library must be stored: " + name)
    changed = []
    for name in old:
        if old[name]["compression"] != new[name]["compression"]:
            raise ValueError(f"Compression method changed: {name}")
        if old[name] != new[name]:
            changed.append(name)
            if name not in allowed:
                raise ValueError(f"Unexpected changed entry: {name}")
    return {"changed_entries": changed, "added_entries": sorted(additions), "preserved_payload_entries": len(old) - len(changed),
            "class_count": len(owners), "entries": new}
