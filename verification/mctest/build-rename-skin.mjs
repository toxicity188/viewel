import assert from "node:assert/strict";
import {readFile} from "node:fs/promises";
import {fileURLToPath} from "node:url";
import {createRequire} from "node:module";

const sharp = createRequire(import.meta.url)("./artifacts/comparison-tools/node_modules/sharp");
const local = p => fileURLToPath(new URL(p, import.meta.url));
const source = await readFile(local("../../reference-ui/04-rename.svg"), "utf8");
const png = await sharp(local("../../reference-ui/04-rename.png")).removeAlpha().raw().toBuffer();
const field = source.match(/width="352" height="224" fill="(#[0-9a-f]+)"/)[1];
assert.equal("#" + png.subarray(0, 3).toString("hex"), field);
const defs = source.match(/<defs>[\s\S]*?<\/defs>/)[0];
const pen = source.match(/<g transform="translate\(47 65\)[^>]+>([\s\S]*?)<\/g>/)[1];
const boxes = [[26, 46], [75, 46], [133, 46]];
for (let row = 0; row < 4; row++) for (let col = 0; col < 9; col++) boxes.push([7 + 18 * col, row === 3 ? 141 : 83 + 18 * row]);
const well = ([x, y]) => `<rect x="${x}" y="${y}" width="18" height="18" fill="#89643c"/><rect x="${x + 1}" y="${y + 1}" width="16" height="16" fill="#272228"/><path d="M${x + 2} ${y + 16}v-14h14" fill="none" stroke="#514034"/>`;
const corners = [[0, 0, 1, 1], [176, 0, -1, 1], [0, 166, 1, -1], [176, 166, -1, -1]].map(([x, y, a, b]) => `<path transform="translate(${x} ${y}) scale(${a} ${b})" d="M2 2h12v2H5v3H4v7H2Z" fill="#d7b477"/>`).join("");
const image = `<svg xmlns="http://www.w3.org/2000/svg" width="176" height="166">${defs}
<rect width="176" height="166" fill="${field}"/><rect x="1.5" y="1.5" width="173" height="163" fill="url(#paper)" stroke="#89643c"/><rect x="4.5" y="4.5" width="167" height="157" fill="url(#grain)" stroke="#594632"/>${corners}
<rect x="9.5" y="9.5" width="42" height="29" fill="#272228" stroke="#89643c"/><g transform="translate(20 14) scale(1.2)">${pen}</g>
<path d="M59 17.5h109" stroke="#89643c"/><rect x="59" y="20" width="110" height="16" fill="#89643c"/><rect x="60" y="21" width="108" height="14" fill="#181519"/>
<rect x="9.5" y="41.5" width="157" height="27" fill="#272228" stroke="#514034"/>${boxes.map(well).join("")}
<path d="M52 55h11m-5.5-5.5v11m43-5.5h17l-5-5m5 5-5 5" fill="none" stroke="#d7b477" stroke-width="2"/>
<rect x="7" y="71" width="68" height="10" fill="#b8a98e"/></svg>`;
// AnvilScreen draws the EditBox before the inventory title. Preserve its full editable interior.
const aperture = Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="176" height="166"><rect x="61" y="21" width="106" height="13" fill="white"/></svg>');
await sharp(Buffer.from(image)).composite([{input: aperture, blend: "dest-out"}]).png().toFile(local("../../test-plugin/src/main/resources/journal/rename_border.png"));
