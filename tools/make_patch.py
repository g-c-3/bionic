#!/usr/bin/env python3
"""Writes the changes that turn one APK into another: make_patch.py OLD NEW PATCH

Format: "MYP1", new size (4 bytes), SHA-256 of the new file, then gzipped steps:
1 offset length difference... = old bytes plus the difference, byte by byte; 2 length bytes = new bytes; 0 = end.
Numbers are big-endian. A rebuilt program differs by many small address changes, so a step carries on across them:
the difference is then nearly all zeros and packs to almost nothing. No library on either side.
The reader in the app is app/src/sideload/.../update/Patch.kt.
"""
import gzip, hashlib, struct, sys

KEY, STEP = 16, 4  # where a step may start: a shared run of KEY + STEP - 1 bytes
GIVE_UP = 64  # a step ends once it has this many more misses than hits

def reach(old, new, o, n, step):
    """How far from old[o], new[n] in direction step the two stay mostly equal."""
    score = best = length = i = 0
    while 0 <= o + i * step < len(old) and 0 <= n + i * step < len(new) and score > best - GIVE_UP:
        score += 1 if old[o + i * step] == new[n + i * step] else -1
        i += 1
        if score > best:
            best, length = score, i
    return length

def make(old, new):
    index = {}
    for i in range(0, len(old) - KEY + 1, STEP):
        index.setdefault(old[i:i + KEY], i)
    body = bytearray()
    done = at = 0  # new[:done] is already written

    def literal(end):
        if end > done:
            body.extend(struct.pack(">BI", 2, end - done) + new[done:end])

    while at + KEY <= len(new):
        start = index.get(new[at:at + KEY])
        if start is None:
            at += 1
            continue
        back = min(reach(old, new, start - 1, at - 1, -1), at - done)
        length = back + reach(old, new, start, at, 1)
        at, start = at - back, start - back
        literal(at)
        body.extend(struct.pack(">BII", 1, start, length))
        body.extend((n - o) & 255 for o, n in zip(old[start:start + length], new[at:at + length]))
        at = done = at + length
    literal(len(new))
    body.append(0)
    return b"MYP1" + struct.pack(">I", len(new)) + hashlib.sha256(new).digest() + gzip.compress(bytes(body), mtime=0)

def apply(old, patch):
    size, digest = struct.unpack(">I", patch[4:8])[0], patch[8:40]
    body, new, at = gzip.decompress(patch[40:]), bytearray(), 0
    while body[at]:
        if body[at] == 1:
            start, length = struct.unpack(">II", body[at + 1:at + 9])
            at += 9
            new += bytes((o + d) & 255 for o, d in zip(old[start:start + length], body[at:at + length]))
        else:
            length = struct.unpack(">I", body[at + 1:at + 5])[0]
            at += 5
            new += body[at:at + length]
        at += length
    assert len(new) == size and hashlib.sha256(new).digest() == digest
    return bytes(new)

if __name__ == "__main__":
    old_path, new_path, patch_path = sys.argv[1:]
    old, new = open(old_path, "rb").read(), open(new_path, "rb").read()
    patch = make(old, new)
    assert apply(old, patch) == new
    open(patch_path, "wb").write(patch)
    print(f"{patch_path}: {len(patch)} bytes for {len(new)}")
