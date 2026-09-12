"""Rename the pinned APK identity without rebuilding its compiled XML or resource IDs."""
import struct


def chunks(data, start):
    while start < len(data):
        kind, header, size = struct.unpack_from("<HHI", data, start)
        if header < 8 or size < header or start + size > len(data):
            raise ValueError("Invalid Android resource chunk")
        yield start, kind, header, size
        start += size
    if start != len(data):
        raise ValueError("Trailing resource chunk bytes")


def identity_strings(package):
    return [package, package + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            package + ".androidx-startup", package + ".firebaseinitprovider"]


def manifest_identity(data, old, new):
    if struct.unpack_from("<HHI", data) != (3, 8, len(data)):
        raise ValueError("Expected binary Android Manifest")
    pools = [c for c in chunks(data, 8) if c[1] == 1]
    if len(pools) != 1:
        raise ValueError("Expected one Manifest string pool")
    at, _, header, size = pools[0]
    count, styles, flags, strings_at, styles_at = struct.unpack_from("<5I", data, at + 8)
    if header != 28 or styles or flags or styles_at or strings_at != 28 + count * 4:
        raise ValueError("Manifest pool format differs from pinned input")
    strings = []
    for index in range(count):
        offset = struct.unpack_from("<I", data, at + 28 + index * 4)[0]
        pos = at + strings_at + offset
        length = struct.unpack_from("<H", data, pos)[0]
        if length & 0x8000 or data[pos + 2 + length * 2:pos + 4 + length * 2] != b"\0\0":
            raise ValueError("Unexpected Manifest string encoding")
        strings.append(data[pos + 2:pos + 2 + length * 2].decode("utf-16le"))
    mapping = dict(zip(identity_strings(old), identity_strings(new)))
    if all(s in strings for s in mapping.values()) and not any(s in strings for s in mapping):
        return data
    if any(strings.count(s) != 1 for s in mapping) or any(s in strings for s in mapping.values()):
        raise ValueError("Manifest package/authority identity mismatch")
    payload, offsets = bytearray(), []
    for value in strings:
        encoded = mapping.get(value, value).encode("utf-16le")
        offsets.append(len(payload))
        payload.extend(struct.pack("<H", len(encoded) // 2) + encoded + b"\0\0")
    payload.extend(b"\0" * (-len(payload) % 4))
    pool = struct.pack("<HH6I", 1, 28, strings_at + len(payload), count, 0, 0, strings_at, 0)
    pool += struct.pack("<" + "I" * count, *offsets) + payload
    result = bytearray(data[:at] + pool + data[at + size:])
    struct.pack_into("<I", result, 4, len(result))
    return bytes(result)


def resource_identity(data, old, new):
    if struct.unpack_from("<HHI", data) != (2, 12, len(data)):
        raise ValueError("Expected compiled resource table")
    packages = [c for c in chunks(data, 12) if c[1] == 0x200]
    if len(packages) != 1 or packages[0][2] != 288:
        raise ValueError("Resource package layout differs from pinned input")
    at = packages[0][0] + 12
    current = data[at:at + 256].decode("utf-16le").split("\0")[0]
    if current == new:
        return data
    if current != old or len(new.encode("utf-16le")) > 254:
        raise ValueError("Resource package identity mismatch")
    result = bytearray(data)
    result[at:at + 256] = new.encode("utf-16le").ljust(256, b"\0")
    return bytes(result)
