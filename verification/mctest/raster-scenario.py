"""Verify the loopback client's map pixels. Requires an applied pack, Node, MCTest and Pillow."""
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUTPUT = HERE / "artifacts" / "raster"
OUTPUT.mkdir(parents=True, exist_ok=True)


def call(tool, **args):
    response = subprocess.check_output(["node", str(HERE / "probe.mjs"), tool, json.dumps(args)], encoding="utf-8")
    return next(json.loads(line) for line in response.splitlines() if line.startswith("{"))


def capture(name):
    info = call("mc_screenshot", name=name, maxSize=256)
    path = OUTPUT / (name + ".png")
    shutil.copyfile(info["path"], path)
    return Image.open(path).convert("RGB")


def verify_maps(image, scale, step):
    red = (255, 51, 51)
    land = (64, 136, 85) if step == 0 else (80, 170, 102)
    water = (49, 89, 136)
    markers = [(x, y) for y in range(image.height // 4, image.height * 2 // 3)
               for x in range(image.width // 4, image.width * 3 // 4) if image.getpixel((x, y)) == red]
    xs = sorted({x for x, _ in markers})
    starts = [x for x in xs if x - 1 not in xs]
    assert len(starts) == 4, starts
    origins = []
    for (w, h, zoom), left in zip([(8, 8, 1), (16, 16, 2), (32, 32, 1), (24, 12, 1)], starts):
        unit = zoom * scale
        x0 = left - (step + 1) * unit
        y0 = min(y for x, y in markers if x == left) - (h // 2 + 1) * unit
        origins.append((x0, y0))
        for y in range(h):
            for x in range(w):
                px, py = x0 + x * unit, y0 + y * unit
                colors = {image.getpixel((px + dx, py + dy)) for dy in range(unit) for dx in range(unit)}
                dx, dy = x - step - 1, y - h // 2 - 1
                if dx == dy == 0:
                    expected = red
                elif abs(dx) + abs(dy) == 1:
                    expected = (255, 255, 255)
                elif x + y < 4:
                    assert colors.isdisjoint((land, water, red)), (w, x, y, colors)
                    continue
                else:
                    expected = land if x < w // 2 + y % 3 else water
                assert colors == {expected}, (w, x, y, expected, colors)
    assert len({y for _, y in origins}) == 1, origins
    assert [b[0] - a[0] for a, b in zip(origins, origins[1:])] == [v * scale for v in (14, 38, 38)]
    return origins


def verify_profile(skin):
    call("mc_command", command="vieweltest profile", ticks=20)
    snapshot = call("mc_snapshot")
    assert snapshot["screen"]["simpleName"] == "DialogListDialogScreen"
    content = "".join(widget["text"] for widget in snapshot["widgets"])
    assert "Player Profile" in content
    # A vanilla fallback is a single sheet glyph. Require runs of raster row glyphs.
    assert all(chr(0xe100 + row) in content for row in range(8))
    frame = capture("raster-profile")
    source = Image.open(skin).convert("RGBA")
    face = Image.new("RGBA", (8, 8), "black")
    face.alpha_composite(source.crop((8, 8, 16, 16)))
    face.alpha_composite(source.crop((40, 8, 48, 16)))
    face = face.convert("RGB")
    widget = next(w for w in snapshot["widgets"] if "Player Profile" in w["text"])
    scale = snapshot["guiScale"]
    # The 48-pixel portrait is centered in the 58-wide slot at (26, 63).
    x = (widget["x"] + (widget["w"] - 352) // 2 + 31) * scale
    y = (widget["y"] + 4 + 63) * scale
    size = 48 * scale
    expected = face.resize((size, size), Image.Resampling.NEAREST)
    assert frame.crop((x, y, x + size, y + size)) == expected, ("Face color mismatch", x, y)
    print("PASS profile row glyphs and 64 face/hat colors", (x, y))


if __name__ == "__main__":
    if len(sys.argv) == 2:
        verify_profile(sys.argv[1])
    call("mc_command", command="vieweltest raster", ticks=12)
    screen = call("mc_snapshot")
    assert screen["screen"]["simpleName"] == "DialogListDialogScreen"
    scale = screen["guiScale"]
    before = verify_maps(capture("raster-before"), scale, 0)
    widget = next(w for w in screen["widgets"] if "Move player" in w["text"])
    assert "Marker 0" in widget["text"]
    # The centered 176-wide Canvas uses the declared image and button coordinates.
    left = widget["x"] + (widget["w"] - 176) // 2
    top = widget["y"] + 4
    assert before == [((left + x) * scale, (top + 18) * scale) for x in (8, 22, 60, 98)], before
    call("mc_click", x=left + 8 + 52, y=top + 63 + 9)
    time.sleep(0.4)
    assert any("Marker 3" in w["text"] for w in call("mc_snapshot")["widgets"])
    call("mc_hover", x=left + 42, y=top + 72)
    assert verify_maps(capture("raster-after"), scale, 3) == before
    print("PASS map dimensions, scale, transparent cells, colors, marker movement and origins", before)
