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
            glow = max(0.0, 1.0 - dist / (size * 0.60)) ** 2.2
            r, g, b = int(8 + 38 * glow), int(8 + 2 * glow), int(11 + 6 * glow)
            in_left = (0.28 <= nx <= 0.39) and (0.23 <= ny <= 0.77)
            in_right = (0.61 <= nx <= 0.72) and (0.23 <= ny <= 0.77)
            diag_x = 0.28 + (ny - 0.23) * (0.61 - 0.28) / (0.77 - 0.23)
            in_shadow = (0.23 <= ny <= 0.77) and (diag_x - 0.04 <= nx <= diag_x + 0.145)
            in_diag = (0.23 <= ny <= 0.77) and (diag_x <= nx <= diag_x + 0.115)
            if in_left or in_right:
                r, g, b = 169, 6, 14
            if (in_left or in_right) and in_shadow and not in_diag:
                r, g, b = 90, 3, 8
            if in_diag:
                r, g, b = 229, 9, 20
            row.extend((r, g, b, 255))
        rows.append(bytes(row))
    raw = b"".join(rows)
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(raw, 6)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)

res = Path("app/src/main/res")
for folder, sz in {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96, "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}.items():
    write_png(res / folder / "ic_launcher.png", sz, False)
    write_png(res / folder / "ic_launcher_round.png", sz, True)
print("Generated Obsidian Crimson N PNGs!")
