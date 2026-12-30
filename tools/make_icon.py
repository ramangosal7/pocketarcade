#!/usr/bin/env python3
"""Generate a simple Ludo-style launcher icon PNG (pure stdlib)."""
import struct, zlib, math, os

W = H = 192
# colors: bg dark, red, green, yellow, blue circles
def png(path):
    px = [[(0x26, 0x32, 0x38, 255) for _ in range(W)] for _ in range(H)]
    cx, cy, R = W / 2, H / 2, W * 0.42
    # board circle (white)
    for y in range(H):
        for x in range(W):
            if (x - cx) ** 2 + (y - cy) ** 2 <= R * R:
                px[y][x] = (255, 255, 255, 255)
    # four quarter circles
    quarters = [((0.30, 0.30), (0xE5, 0x39, 0x35)), ((0.70, 0.30), (0x43, 0xA0, 0x47)),
                ((0.70, 0.70), (0xFD, 0xD8, 0x35)), ((0.30, 0.70), (0x1E, 0x88, 0xE5))]
    qr = R * 0.55
    for (fx, fy), col in quarters:
        qx, qy = W * fx, H * fy
        for y in range(H):
            for x in range(W):
                if (x - qx) ** 2 + (y - qy) ** 2 <= qr * qr:
                    px[y][x] = (*col, 255)
    # center dot
    for y in range(H):
        for x in range(W):
            if (x - cx) ** 2 + (y - cy) ** 2 <= (R * 0.18) ** 2:
                px[y][x] = (0x21, 0x21, 0x21, 255)

    raw = b""
    for row in px:
        raw += b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row)

    def chunk(tag, data):
        c = tag + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0)
    out = (b"\x89PNG\r\n\x1a\n"
           + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9))
           + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(out)
    print("wrote", path)

png(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "app/src/main/res/mipmap-xxhdpi/ic_launcher.png"))