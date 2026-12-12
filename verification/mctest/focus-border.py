"""Framebuffer A/B check for the loopback journal pack. Requires a connected test client and Pillow."""
import json
import shutil
import subprocess
import time
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
CONFIG = HERE / "../../test-plugin/run/plugins/ViewelTest/config.yml"
LOG = HERE / "../../test-plugin/run/logs/latest.log"
OUTPUT = HERE / "artifacts/focus-border"
OUTPUT.mkdir(parents=True, exist_ok=True)


def call(tool, **args):
    result = subprocess.check_output(["node", str(HERE / "probe.mjs"), tool, json.dumps(args)], text=True)
    return next(json.loads(line) for line in result.splitlines() if line.startswith("{"))


def command(value):
    call("mc_command", command=value, ticks=10)


def reload():
    offset = LOG.stat().st_size
    command("vieweltest pack-reload")
    for _ in range(25):
        with LOG.open("rb") as log:
            log.seek(offset)
            lines = log.read().decode(errors="replace").splitlines()
        hashes = [line.split("Journal pack ")[1].split(" ")[0] for line in lines if "Journal pack " in line]
        if hashes and any("SUCCESSFULLY_LOADED " + hashes[0] in line for line in lines):
            return hashes[0]
        for widget in call("mc_snapshot")["widgets"]:
            if widget.get("type") == "button" and widget.get("text") in ("Yes", "예"):
                call("mc_click_widget", id=widget["id"])
        time.sleep(.25)
    raise AssertionError("Missing matching client pack acknowledgement")


def capture(name):
    time.sleep(.25)
    path = OUTPUT / (name + ".png")
    shutil.copyfile(call("mc_screenshot", name=name, maxSize=768)["path"], path)
    return Image.open(path).convert("RGB")


def body_probe(mode, kind):
    state = call("mc_snapshot")
    widget = next(w for w in state["widgets"] if w["class"].endswith("FocusableTextWidget"))
    x, y, w, h = (widget[k] for k in ("x", "y", "w", "h"))
    before = capture(mode + "-" + kind + "-before")
    call("mc_click", x=x+2, y=y+3)
    after = capture(mode + "-" + kind + "-after")
    sx, sy = before.width / state["guiWidth"], before.height / state["guiHeight"]
    def white(image):
        return sum(image.getpixel((int((x+i)*sx), int(y*sy))) == (255, 255, 255) for i in range(w))
    counts = white(before), white(after)
    print(mode, kind, "top-edge white pixels at GUI scale:", counts, "of", w, flush=True)
    assert counts[1] >= w-2 if mode == "default" else counts[1] <= 2, counts
    call("mc_key", key="escape")


def sample(mode):
    if call("mc_snapshot")["screen"]:
        call("mc_close_screen")
    command("vieweltest profile")
    body_probe(mode, "canvas")
    command('dialog show @s {type:"minecraft:notice",title:"Probe",body:{type:"minecraft:plain_message",contents:"Focusable text",width:200}}')
    body_probe(mode, "native")
    call("mc_key", key="e")
    time.sleep(.3)
    inventory = call("mc_snapshot")
    assert inventory["screen"]["simpleName"] == "InventoryScreen"
    assert any(w["class"].endswith("SlotWidget") for w in inventory["widgets"])
    inventory_image = capture(mode + "-inventory")
    call("mc_key", key="escape")
    call("mc_key", key="t")
    time.sleep(.3)
    menu = call("mc_snapshot")
    assert menu["screen"]["simpleName"] == "ChatScreen"
    assert any(w["type"] == "textbox" for w in menu["widgets"])
    capture(mode + "-chat")
    call("mc_key", key="escape")
    # Interior of player inventory grid, excluding the portrait and the world.
    cx, cy = inventory_image.width // 2, inventory_image.height // 2
    return inventory_image.crop((cx-140, cy+10, cx+140, cy+110))


original = CONFIG.read_bytes()


def focus_config(enabled):
    key = b"hide-canvas-focus-border:"
    lines = [line for line in original.splitlines() if not line.startswith(key)]
    CONFIG.write_bytes(b"\n".join(lines + [key + (b" true" if enabled else b" false")]) + b"\n")


try:
    command("gamemode survival")
    focus_config(False)
    print("Baseline pack", reload(), flush=True)
    baseline = sample("default")
    focus_config(True)
    print("Enabled pack", reload(), flush=True)
    enabled = sample("enabled")
    print("Inventory grid identical:", baseline.tobytes() == enabled.tobytes(), flush=True)
    assert baseline.tobytes() == enabled.tobytes()
    subprocess.run(["node", str(HERE / "canvas-scenario.mjs"), "--trace"], check=True)
finally:
    if CONFIG.read_bytes() != original:
        CONFIG.write_bytes(original)
        print("Restored pack", reload(), flush=True)
