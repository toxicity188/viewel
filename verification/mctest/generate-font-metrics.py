"""Generate numeric advances from an installed 26.4 client and its indexed assets."""

import io
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

client, assets, index, destination = map(Path, sys.argv[1:5])
archive = zipfile.ZipFile(client)
objects = json.loads(index.read_text())["objects"]


def read(path):
    if len(sys.argv) == 6 and path.startswith("viewel/"):
        return (Path(sys.argv[5]) / Path(path).name).read_bytes()
    if path in objects:
        digest = objects[path]["hash"]
        return (assets / "objects" / digest[:2] / digest).read_bytes()
    return archive.read("assets/" + path)


def location(key, folder=""):
    namespace, path = key.split(":")
    return namespace + "/" + folder + path


def collect(key, result):
    definition = json.loads(read(location(key, "font/") + ".json"))
    for p in definition["providers"]:
        if any(p.get("filter", {}).values()):
            continue
        if p["type"] == "reference":
            collect(p["id"], result)
        elif p["type"] == "space":
            for ch, value in p["advances"].items():
                result.setdefault(ord(ch), (value, 1))
        elif p["type"] == "bitmap":
            image = Image.open(io.BytesIO(read(location(p["file"], "textures/")))).convert("RGBA").getchannel("A")
            rows = p["chars"]
            w, h = image.width // len(rows[0]), image.height // len(rows)
            for y, row in enumerate(rows):
                for x, ch in enumerate(row):
                    if ch == "\0":
                        continue
                    box = image.crop((x * w, y * h, (x + 1) * w, (y + 1) * h)).getbbox()
                    right = box[2] if box else 0
                    result.setdefault(ord(ch), (int(right * p.get("height", 8) / h + 0.5) + 1, 1))
        elif p["type"] == "unihex":
            overrides = [
                (ord(v["from"]), ord(v["to"]), v["right"] - v["left"] + 1)
                for v in p.get("size_overrides", [])
            ]
            with zipfile.ZipFile(io.BytesIO(read(location(p["hex_file"])))) as z:
                for name in z.namelist():
                    if not name.endswith(".hex"):
                        continue
                    for line in z.read(name).splitlines():
                        code, data = line.split(b":")
                        cp, stride = int(code, 16), len(data) // 16
                        bits = 0
                        for i in range(0, len(data), stride):
                            bits |= int(data[i : i + stride], 16)
                        width = bits.bit_length() - (bits & -bits).bit_length() + 1 if bits else stride * 4
                        width = next((w for a, b, w in overrides if a <= cp <= b), width)
                        result.setdefault(cp, (width // 2 + 1, 0.5))
        else:
            raise ValueError(p["type"])


metrics = {}
collect("viewel:caption" if len(sys.argv) == 6 else "minecraft:default", metrics)
if len(sys.argv) == 6:
    default = {}
    collect("minecraft:default", default)
    metrics = {cp: value for cp, value in metrics.items() if default.get(cp) != value}
ranges = []
for cp, value in sorted(metrics.items()):
    if ranges and cp == ranges[-1][1] + 1 and value == ranges[-1][2]:
        ranges[-1][1] = cp
    else:
        ranges.append([cp, cp, value])
destination.parent.mkdir(parents=True, exist_ok=True)
import struct
destination.write_bytes(b"".join(struct.pack(">IIff", a, b, *v) for a, b, v in ranges))
