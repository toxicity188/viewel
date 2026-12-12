// Install sharp in the ignored artifacts/comparison-tools prefix before running.
import {createRequire} from "node:module";
import {fileURLToPath} from "node:url";
import {mkdir, readdir, readFile, writeFile} from "node:fs/promises";
import assert from "node:assert/strict";

const sharp = createRequire(import.meta.url)("./artifacts/comparison-tools/node_modules/sharp");
const dir = (path) => fileURLToPath(new URL(path, import.meta.url));
const refs = dir("../../reference-ui/"), raw = dir("artifacts/design-comparison/");
const out = dir("../../docs/design-comparison/");
await mkdir(out, {recursive: true});
const manifest = JSON.parse(await readFile(refs + "layout-manifest.json", "utf8"));
const rows = [];
const images = [];
const visual = [];
// The historical contact sheets contain only the numbered screens. The forge has separate captures.
for (const name of (await readdir(refs)).filter(f => /^\d{2}-.*\.svg$/.test(f)).sort()) {
    const id = name.slice(0, -4), s = JSON.parse(await readFile(raw + id + ".json", "utf8"));
    const editor = id === "04-rename";
    const ref = await sharp(await readFile(refs + name)).resize(1056, 672, {fit: "contain", background: "#201b20"}).png().toBuffer();
    const {width, height} = await sharp(ref).metadata();
    assert.equal(width, 1056);
    assert.equal(height, 672);
    await writeFile(out + id + "-svg.png", ref);
    const original = raw + id + ".png";
    await sharp(original).jpeg({quality: 90}).toFile(out + id + "-client.jpg");
    const actual = await sharp(original).metadata(), scale = actual.width / s.gui[0];
    assert.equal(scale, actual.height / s.gui[1]);
    let scene = sharp(original);
    if (editor && s.screen.endsWith("AnvilScreen")) {
        scene = scene.extract({left: (actual.width - 176 * scale) / 2, top: (actual.height - 166 * scale) / 2, width: 176 * scale, height: 166 * scale});
    } else if (s.scene) {
        const [x, y, w, h] = s.scene;
        scene = scene.extract({left: x * scale, top: y * scale, width: w * scale, height: h * scale});
    }
    const view = await scene.resize(704, 448, {fit: "contain", background: "#181818"}).removeAlpha().png().toBuffer();
    const design = await sharp(ref).resize(704, 448).png().toBuffer();
    const pair = await sharp({create: {width: 1416, height: 448, channels: 3, background: "#ddd"}})
        .composite([{input: design, left: 0, top: 0}, {input: view, left: 712, top: 0}]).jpeg({quality: 92}).toBuffer();
    await writeFile(out + id + "-pair.jpg", pair);
    images.push({id, pair});
    if (!s.scene) continue;
    const px = await sharp(view).raw().toBuffer();
    const at = (x, y) => px.readUIntBE(3 * ((y * 2) * 704 + x * 2), 3);
    const compare = async (left, right) => {
        const normalize = input => sharp(input).resize(352, 224).removeAlpha().toColourspace("srgb").raw().toBuffer();
        const [a, b] = await Promise.all([normalize(left), normalize(right)]);
        let error = 0;
        for (let i = 0; i < a.length; i++) error += Math.abs(a[i] - b[i]);
        return +(error / a.length).toFixed(2);
    };
    const order = images.length - 1;
    const sheet = out + "before/overview-" + (Math.floor(order / 5) + 1) + ".jpg";
    const sample = (path, left) => sharp(path).extract({left, top: order % 5 * 248 + 24, width: 352, height: 224}).png().toBuffer();
    const [oldReference, oldClient] = await Promise.all([sample(sheet, 0), sample(sheet, 356)]);
    const stats = {id, scene: s.scene, rgbErrorBefore: await compare(oldReference, oldClient), rgbErrorAfter: await compare(design, view)};
    if (id.startsWith("01-profile")) {
        const bright = [];
        for (let y = 57; y < 115; y++) for (let x = 26; x < 83; x++) {
            const color = at(x, y);
            if (((color >> 16) & 255) > 140) bright.push([x, y]);
        }
        if (bright.length) stats.portraitInkBounds = [
            Math.min(...bright.map(p => p[0])), Math.min(...bright.map(p => p[1])),
            Math.max(...bright.map(p => p[0])) - Math.min(...bright.map(p => p[0])) + 1,
            Math.max(...bright.map(p => p[1])) - Math.min(...bright.map(p => p[1])) + 1];
        stats.fill = {};
        for (const [name, y, color] of [["health", 94, 0xb95051], ["experience", 121, 0x76a776]]) {
            let pixels = 0;
            for (let x = 112; x < 326; x++) if (at(x, y) === color) pixels++;
            stats.fill[name] = {pixels, total: 214, fraction: +(pixels / 214).toFixed(3)};
        }
    }
    if (id === "03-equipment") {
        // The empty-slot sprite has an opaque golden border. Its ink belongs inside the off-hand well.
        const points = [];
        for (let y = 60; y < 94; y++) for (let x = 125; x < 215; x++) if (at(x, y) === 0xb8860b) points.push(x);
        assert(points.length, "Missing empty-slot sprite");
        stats.emptySlotInkX = [Math.min(...points), Math.max(...points)];
        assert(stats.emptySlotInkX[0] >= 129 && stats.emptySlotInkX[1] < 168, "Empty sprite crosses its well: " + stats.emptySlotInkX);
    }
    visual.push(stats);
    // Detect long flat button borders with matching bottom/side edges in the lower scene.
    const boxes = [];
    for (let y = 120; y < 211; y++) for (let x = 2; x < 350;) {
        const color = at(x, y);
        let end = x + 1;
        while (end < 350 && at(end, y) === color) end++;
        if (color === 0x89643c && end - x >= 60 && end - x < 200 && at(x - 1, y) !== color &&
            at(x + 4, y + 1) !== color && at(end - 1, y + 7) === color && at(x, y + 7) === color &&
            Array.from({length: end - x}, (_, i) => at(x + i, y + 17)).every(c => c === color))
            boxes.push([x, y, end - x, 18]);
        x = end;
    }
    const target = manifest.screens[id].buttons;
    assert.equal(boxes.length, target.length, id + " detected rectangles " + JSON.stringify(boxes));
    const matches = target.map((button, i) => {
        const a = button.rect, b = boxes[i];
        const intersection = Math.max(0, Math.min(a[0] + a[2], b[0] + b[2]) - Math.max(a[0], b[0])) *
            Math.max(0, Math.min(a[1] + a[3], b[1] + b[3]) - Math.max(a[1], b[1]));
        return {label: button.label, target: a, observed: b, iou: intersection / (a[2] * a[3] + b[2] * b[3] - intersection)};
    });
    rows.push({id, meanButtonIoU: matches.reduce((n, m) => n + m.iou, 0) / matches.length, buttons: matches});
}
const asyncStates = rows.filter(row => row.id.startsWith("06-async-"));
assert.equal(asyncStates.length, 3);
for (const state of asyncStates.slice(1)) assert.deepEqual(state.buttons.map(b => b.observed), asyncStates[0].buttons.map(b => b.observed));
await writeFile(out + "button-measurements.json", JSON.stringify(rows, null, 2) + "\n");
await writeFile(out + "visual-measurements.json", JSON.stringify(visual, null, 2) + "\n");
for (let i = 0; i < images.length; i += 5) {
    const group = images.slice(i, i + 5), layers = [];
    for (const [j, {pair, id}] of group.entries()) {
        const thumb = await sharp(pair).resize(708, 224).toBuffer();
        const label = Buffer.from('<svg width="708" height="24"><text x="5" y="17" font-family="sans-serif" font-size="15" fill="white">' + id + '   |   SVG / Minecraft</text></svg>');
        layers.push({input: label, left: 0, top: j * 248}, {input: thumb, left: 0, top: j * 248 + 24});
    }
    await sharp({create: {width: 708, height: group.length * 248, channels: 3, background: "#222"}}).composite(layers).jpeg({quality: 90}).toFile(out + "overview-" + (i / 5 + 1) + ".jpg");
}
if ((await readdir(raw)).includes("profile-wide-ko.png")) {
    await sharp(raw + "profile-wide-ko.png").jpeg({quality: 90}).toFile(out + "profile-wide-ko-client.jpg");
}
console.log(rows.map(r => r.id + " " + (100 * r.meanButtonIoU).toFixed(1) + "%").join("\n"));
