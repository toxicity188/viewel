import {readFile, writeFile} from "node:fs/promises";
import {createRequire} from "node:module";

const sharp = createRequire(import.meta.url)("./artifacts/comparison-tools/node_modules/sharp");
const root = new URL("../../test-plugin/src/main/resources/", import.meta.url);
const path = new URL("journal/caption.json", root);
const font = JSON.parse(await readFile(path, "utf8"));
const korean = font.providers.find(provider => provider.file === "viewel:font/caption_ko.png");
const profile = await readFile(new URL("profile.yml", root), "utf8");
const actions = "강화 추가 강화 재시도 진행 확인 재료 부족";
const chars = [...new Set((profile + actions).match(/[가-힣]/g))].sort();
const rows = Math.ceil(chars.length / 16);
korean.chars = Array.from({length: rows}, (_, row) =>
    chars.slice(row * 16, row * 16 + 16).join("").padEnd(16, "\0")
);
const cells = chars.map((char, i) =>
    '<text x="' + i % 16 * 18 + '" y="' + (Math.floor(i / 16) * 18 + 15) + '">' + char + '</text>'
);
const svg = '<svg xmlns="http://www.w3.org/2000/svg" width="288" height="' + rows * 18 + '">' +
    '<g fill="white" font-family="Noto Sans KR" font-size="17">' + cells.join("") + '</g></svg>';
await writeFile(new URL("journal/caption_ko.png", root), await sharp(Buffer.from(svg)).png().toBuffer());
await writeFile(path, JSON.stringify(font, null, 2) + "\n");
