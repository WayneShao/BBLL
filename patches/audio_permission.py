"""Append only RECORD_AUDIO to the pinned binary Manifest, preserving existing nodes and IDs."""
import struct


def add_record_audio(data):
    permission = "android.permission.RECORD_AUDIO"
    if struct.unpack_from("<HHI", data) != (3, 8, len(data)): raise ValueError("Expected binary Manifest")
    at = 8; pool = None; nodes = []
    while at < len(data):
        kind, header, size = struct.unpack_from("<HHI", data, at)
        if size < header or at + size > len(data): raise ValueError("Invalid Manifest chunk")
        if kind == 1: pool = (at, header, size)
        nodes.append((at, kind, size)); at += size
    if pool is None: raise ValueError("Missing Manifest pool")
    at, header, size = pool
    count, styles, flags, strings_at, styles_at = struct.unpack_from("<5I", data, at + 8)
    if header != 28 or styles or flags or styles_at or strings_at != 28 + count * 4: raise ValueError("Manifest pool format changed")
    values = []
    for index in range(count):
        offset = struct.unpack_from("<I", data, at + 28 + index * 4)[0]; p = at + strings_at + offset
        length = struct.unpack_from("<H", data, p)[0]
        if length & 0x8000: raise ValueError("Unexpected long string")
        values.append(data[p + 2:p + 2 + length * 2].decode("utf-16le"))
    if permission in values: return data
    template = None; insert_at = None
    for pos, kind, length in nodes:
        if kind != 0x102: continue
        name = values[struct.unpack_from("<I", data, pos + 20)[0]]
        if name == "application" and insert_at is None: insert_at = pos
        if name == "uses-permission" and template is None:
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", data, pos + 24)
            if attr_count != 1 or attr_size != 20: continue
            attr = pos + 16 + attr_start
            if values[struct.unpack_from("<I", data, attr + 4)[0]] != "name": continue
            end_kind, _, end_size = struct.unpack_from("<HHI", data, pos + length)
            if end_kind != 0x103 or end_size != 24: raise ValueError("Permission end node mismatch")
            template = bytearray(data[pos:pos + length + end_size])
            struct.pack_into("<I", template, attr - pos + 8, count)
            struct.pack_into("<I", template, attr - pos + 16, count)
    if template is None or insert_at is None: raise ValueError("Manifest permission insertion point absent")
    values.append(permission); payload = bytearray(); offsets = []
    for value in values:
        offsets.append(len(payload)); encoded = value.encode("utf-16le"); payload += struct.pack("<H", len(encoded) // 2) + encoded + b"\0\0"
    payload += b"\0" * (-len(payload) % 4); new_start = 28 + len(values) * 4
    new_pool = struct.pack("<HH6I", 1, 28, new_start + len(payload), len(values), 0, 0, new_start, 0) + struct.pack("<" + "I" * len(values), *offsets) + payload
    result = bytearray(data[:at] + new_pool + data[at + size:insert_at] + template + data[insert_at:])
    struct.pack_into("<I", result, 4, len(result)); return bytes(result)
