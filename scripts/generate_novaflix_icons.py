import struct, zlib
from pathlib import Path

def write_png(path: Path, size: int, is_round: bool):
    cx = cy = (size - 1) / 2.0
    r_max = size * 0.49
    rows = []
    for y in range(size):
        row = bytearray([0])
        ny = y / float(size)
        for x in range(size):
            nx = x / float(size)
            dx, dy = x - cx, y - cy
            dist = (dx * dx + dy * dy) ** 0.5
            if is_round and dist > r_max:
                row.extend((0, 0, 0, 0))
                continue
            glow = max(0.0, 1.0 - dist / (size * 0.62)) ** 2.2
            r, g, b, a = int(10 + 48 * glow), int(11 + 4 * glow), int(15 + 9 * glow), 255
            if abs(dist - size * 0.41) < max(1.0, size * 0.015):
                r, g, b = 120, 12, 20
            in_left = (0.27 <= nx <= 0.38) and (0.24 <= ny <= 0.76)
            in_right = (0.62 <= nx <= 0.73) and (0.24 <= ny <= 0.76)
            diag_x = 0.27 + (ny - 0.24) * (0.62 - 0.27) / (0.76 - 0.24)
            in_diag = (0.24 <= ny <= 0.76) and (diag_x <= nx <= diag_x + 0.115)
            if in_left or in_right:
                r, g, b = 178, 7, 16
            if in_diag:
                r, g, b = 229, 9, 20
            if 0.635 <= nx <= 0.715 and 0.31 <= ny <= 0.43:
                t = (nx - 0.635) / 0.08
                if abs(ny - 0.37) <= 0.055 * (1.0 - t):
                    r, g, b = 255, 255, 255
            row.extend((r, g, b, a))
        rows.append(bytes(row))
    raw = b"".join(rows)
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(raw, 6)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)

DENSITIES = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96, "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
res = Path("app/src/main/res")
for folder, sz in DENSITIES.items():
    write_png(res / folder / "ic_launcher.png", sz, False)
    write_png(res / folder / "ic_launcher_round.png", sz, True)
print("Generated Obsidian Crimson launcher PNGs for all 5 densities!")
