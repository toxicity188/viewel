import assert from "node:assert/strict";
import {createRequire} from "node:module";
import {access, mkdir, readFile, writeFile} from "node:fs/promises";
import {fileURLToPath} from "node:url";

const sharp = createRequire(import.meta.url)("./artifacts/comparison-tools/node_modules/sharp");
const path = rel => fileURLToPath(new URL(rel, import.meta.url));
const root = path("../../docs/design-comparison/alignment/");
const raw = path("artifacts/design-comparison/");
await mkdir(root, {recursive: true});
const layout = JSON.parse(await readFile(path("../../docs/design-comparison/button-measurements.json")));
const results = [];
const cases = layout.map(r => [r.id, r.buttons.find(b => b.label !== "Previous" && b.label !== "이전").observed]);
cases.push(["02-stats", [42, 45, 165, 18]], ["05-animation", [140, 108, 21, 18]]);
for (const [index, [id, [x, y, w, h]]] of cases.entries()) {
    const key = index < layout.length ? id : id + "-row";
    const meta = JSON.parse(await readFile(raw + id + ".json"));
    const [left, top] = meta.scene;
    const crop = src => sharp(src).extract({left: 2 * (left + x), top: 2 * (top + y), width: w * 2, height: h * 2}).removeAlpha().png().toBuffer();
    const old = root + key + "-before.png";
    try {
        await access(old);
    } catch {
        await writeFile(old, await crop(path("artifacts/alignment-before/") + id + ".png"));
    }
    const before = await readFile(old), after = await crop(raw + id + ".png");
    const margins = async buffer => {
        const data = await sharp(buffer).raw().toBuffer();
        const ink = [];
        for (let yy = 0; yy < h; yy++) for (let xx = 4; xx < w - 4; xx++) {
            const offset = 3 * (yy * 2 * w * 2 + xx * 2);
            if (data[offset] >= 210 && data[offset + 1] >= 186 && data[offset + 2] >= 145) ink.push(yy);
        }
        assert(ink.length, key + " missing caption ink");
        return [Math.min(...ink), h - 1 - Math.max(...ink)];
    };
    const afterMargins = await margins(after);
    assert(Math.abs(afterMargins[0] - afterMargins[1]) <= 1, key + " caption off center: " + afterMargins);
    results.push({id: key, rect: [x, y, w, h], before: await margins(before), after: afterMargins});
    const width = 4 * w, height = 4 * h;
    const zoom = buf => sharp(buf).resize(width, height, {kernel: "nearest"}).png().toBuffer();
    await sharp({create: {width, height: 2 * height + 4, channels: 3, background: "#201b20"}}).composite([
        {input: await zoom(before), left: 0, top: 0}, {input: await zoom(after), left: 0, top: height + 4}
    ]).png().toFile(root + key + "-zoom.png");
}
await writeFile(root + "measurements.json", JSON.stringify(results, null, 2) + "\n");
const buttonMargins = [];
for (const {id, buttons} of layout) {
    const {scene: [left, top]} = JSON.parse(await readFile(raw + id + ".json"));
    const {data, info} = await sharp(raw + id + ".png").removeAlpha().raw().toBuffer({resolveWithObject: true});
    for (const {label, observed: [x, y, width, height]} of buttons) {
        let first = height, last = -1;
        for (let dy = 0; dy < height; dy++) for (let dx = 4; dx < width - 4; dx++) {
            const offset = 3 * (2 * (top + y + dy) * info.width + 2 * (left + x + dx));
            if (data[offset] >= 210 && data[offset + 1] >= 186 && data[offset + 2] >= 145) {
                first = Math.min(first, dy);
                last = Math.max(last, dy);
            }
        }
        const bottom = height - 1 - last;
        assert(last >= first && Math.abs(first - bottom) <= 1, id + " " + label + " caption bounds");
        buttonMargins.push({id, label, top: first, bottom});
    }
}
await writeFile(root + "button-caption-margins.json", JSON.stringify(buttonMargins, null, 2) + "\n");
const reference = await sharp(path("../../reference-ui/04-rename.png")).resize(704, 664, {fit: "contain", background: "#201b20"}).png().toBuffer();
const screen = sharp(raw + "04-rename.png"), meta = await screen.metadata();
// Check the real EditBox and item stacks survived the title glyph draw pass.
const viewport = await screen.clone().extract({left: (meta.width - 352) / 2, top: (meta.height - 332) / 2, width: 352, height: 332}).removeAlpha().raw().toBuffer();

function bright(x, y, width, height) {
    let n = 0;
    for (let j = y; j < y + height; j++) for (let i = x; i < x + width; i++) {
        const offset = 3 * (j * 2 * 352 + i * 2);
        if (Math.min(...viewport.subarray(offset, offset + 3)) > 225) n++;
    }
    return n;
}

const editorInk = {input: bright(61, 21, 106, 13), left: bright(27, 47, 16, 16), middle: bright(76, 47, 16, 16), output: bright(134, 47, 16, 16)};
assert(editorInk.input > 12 && editorInk.left > 12 && editorInk.middle === 0 && editorInk.output > 12, "Native text or item was covered");
await writeFile(root + "rename-native-ink.json", JSON.stringify(editorInk, null, 2) + "\n");
const native = await screen.extract({left: (meta.width - 352) / 2, top: (meta.height - 332) / 2, width: 352, height: 332}).resize(704, 664, {kernel: "nearest"}).png().toBuffer();
await sharp({create: {width: 1416, height: 664, channels: 3, background: "#201b20"}}).composite([
    {input: reference, left: 0, top: 0}, {input: native, left: 712, top: 0}
]).png().toFile(root + "rename-reference-client.png");
console.log(results.map(r => r.id + " " + r.before.join("/") + " " + r.after.join("/")).join("\n"));
