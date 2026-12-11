"""Compare generated cursor advances with colored marker positions in the 26.4 framebuffer."""

import json
import struct
import subprocess
import time
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent


def read_metrics(path):
    return {
        cp: (advance, bold)
        for start, end, advance, bold in struct.iter_unpack(">IIff", path.read_bytes())
        for cp in range(start, end + 1)
    }


def call(tool, **args):
    result = subprocess.check_output(
        ["node", str(HERE / "probe.mjs"), tool, json.dumps(args, ensure_ascii=True)],
        text=True,
    )
    return next(json.loads(line) for line in result.splitlines() if line.startswith("{"))


default = read_metrics(
    ROOT / "resource-pack/src/main/resources/io/github/toxicity188/viewel/pack/default-26.4.bin"
)
caption = default | read_metrics(ROOT / "test-plugin/src/main/resources/journal/caption.metrics")
for font, metrics, bold in [("minecraft:default", default, False), ("viewel:caption", caption, True)]:
    sample = "Wi한日中★𠀀"
    expected = (
        default[ord("|")][0]
        + sum(sum(metrics.get(ord(c), (6, 1))) if bold else metrics.get(ord(c), (6, 1))[0] for c in sample)
        - 4
    )
    command = (
        'dialog show @s {type:notice,title:"Font Metrics",body:{type:plain_message,contents:['
        '{text:"|",color:"#ff0000"},{text:"%s",font:"%s",bold:%s,italic:true},'
        '{text:"\ue012",font:"viewel:journal"},{text:"|",color:"#00ff00"}]}}'
        % (sample, font, str(bold).lower())
    )
    call("mc_command", command=command, ticks=8)
    time.sleep(0.3)
    path = call("mc_screenshot", name="width-" + font.split(":")[1], maxSize=768)["path"]
    image = Image.open(path).convert("RGB")
    gui = call("mc_snapshot")
    scale = image.width / gui["guiWidth"]
    widget = next(w for w in gui["widgets"] if w["class"].endswith("FocusableTextWidget"))
    region = image.crop(
        (0, int(widget["y"] * scale), image.width, int((widget["y"] + widget["h"]) * scale))
    )

    def first(color):
        return min(
            x
            for x in range(region.width)
            for y in range(region.height)
            if region.getpixel((x, y)) == color
        )

    actual = (first((0, 255, 0)) - first((255, 0, 0))) / scale
    print(font, expected, actual, flush=True)
    assert abs(actual - expected) <= 1
    call("mc_key", key="escape")
