import {buttonRect, journalTitle, sceneLeft} from "./journal-coordinates.mjs";
import assert from "node:assert/strict";
import {copyFile, mkdir, writeFile} from "node:fs/promises";
import {fileURLToPath} from "node:url";
import {setTimeout as wait} from "node:timers/promises";
import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";

const base = new URL("./", import.meta.url);
const raw = new URL("artifacts/design-comparison/", base);
await mkdir(raw, {recursive: true});
const client = new Client({name: "viewel-screen-comparison", version: "1"});
await client.connect(new StdioClientTransport({command: process.execPath, args: [fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js", base))], env: {MCTEST_PORT: "25599"}}));

async function read(name, args = {}) {
    const result = await client.callTool({name, arguments: args});
    assert(!result.isError, result.content[0].text);
    return JSON.parse(result.content.find(e => e.type === "text").text);
}

const snap = () => read("mc_snapshot");
const cmd = command => read("mc_command", {command});
const body = s => s.widgets.find(w => w.class.endsWith("FocusableTextWidget"));

async function click(index) {
    const s = await snap(), w = body(s);
    const id = Object.entries({profile: "Player Profile", stats: "Player Stats", equipment: "Equipment", playback: "Animation Showcase", async: "Async Showcase", list: "List"}).find(([, title]) => journalTitle(s)?.includes(title))[0];
    const r = buttonRect(id, index);
    const x = Math.round(sceneLeft(w) + r.x + r.width / 2), y = w.y + 4 + r.y + 10;
    await read("mc_click", {x, y});
    await wait(260);
}

async function capture(id, title, expected, canvas = true) {
    await read("mc_hover", {x: 4, y: 36});
    await wait(250);
    const s = await snap(), w = body(s);
    if (canvas || !s.screen.class.endsWith("AnvilScreen")) assert(journalTitle(s)?.includes(title));
    if (canvas) assert(w?.w >= 352);
    if (expected) assert((w?.text ?? "").includes(expected), id + ": " + w?.text);
    const result = await client.callTool({name: "mc_screenshot", arguments: {name: "comparison-" + id, maxSize: 768}});
    assert(!result.isError, result.content[0].text);
    await copyFile(new URL("run-26.4/mctest/screenshots/comparison-" + id + ".png", base), new URL(id + ".png", raw));
    await writeFile(new URL(id + ".json", raw), JSON.stringify({
        id, title, screen: s.screen.class, gui: [s.guiWidth, s.guiHeight],
        scene: canvas ? [sceneLeft(w), w.y + 4, 352, 224] : null, body: w?.text ?? "", widgets: s.widgets.filter(w => w.type === "textbox" || w.type === "button").map(w => w.text)
    }, null, 2));
    console.log(id, title);
}

try {
    await read("mc_window_resize", {width: process.argv.includes("--wide") ? 1440 : 1280, height: process.argv.includes("--wide") ? 900 : 720});
    await read("mc_connect", {address: "127.0.0.1:25574", timeoutMs: 15000});
    await cmd("gamemode creative");
    await cmd("vieweltest pack");
    await wait(400);
    const yes = (await snap()).widgets.find(w => w.type === "button" && ["예", "Yes"].includes(w.text));
    if (yes) await read("mc_click_widget", {id: yes.id});
    await wait(8500);
    await cmd(process.argv.includes("--anvil-only") ? "vieweltest container" : "vieweltest fixture");
    await wait(350);
    if (process.argv.includes("--anvil-only")) {
        const ko = process.argv.includes("--korean");
        await read("mc_click_slot", {index: 31});
        await wait(500);
        assert((await snap()).screen.class.endsWith("AnvilScreen"));
        await capture(ko ? "anvil-ko" : "anvil-en", "Profile Editor", null, false);
        if (process.argv.includes("--editing")) {
            const field = (await snap()).widgets.find(w => w.type === "textbox");
            await read("mc_click_widget", {id: field.id});
            await read("mc_key", {key: "a", modifiers: ["ctrl"]});
            const draft = ko ? "\uac00\uc628" : "Aster";
            await read("mc_type", {text: draft});
            assert((await snap()).widgets.some(w => w.type === "textbox" && w.text === draft));
            await capture("anvil-draft", "Profile Editor", null, false);
        }
        await read("mc_key", {key: "escape"});
    } else if (process.argv.includes("--korean")) {
        await capture(process.argv.includes("--wide") ? "profile-wide-ko" : "01-profile-ko", "플레이어 프로필", "Steve");
    } else {
        await capture("01-profile", "Player Profile", "Steve");
        await click(1);
        await click(0);
        await wait(400);
        try {
            await capture("03-equipment", "Equipment", "Main hand");
            await click(2);
            await click(0);
            await capture("02-stats", "Player Stats", "12.0");
            await click(0);
        } finally {
            if (journalTitle(await snap())?.includes("Equipment")) await click(0);
        }
        await cmd("vieweltest fixture");
        await wait(250);
        await click(2);
        await capture("04-rename", "Profile Editor", null, false);
        const cancel = (await snap()).widgets.find(w => w.type === "button" && w.text?.endsWith("Cancel"));
        if (cancel) await read("mc_click_widget", {id: cancel.id}); else await read("mc_key", {key: "escape"});
        await wait(700);
        await cmd("vieweltest playback-fixture");
        await cmd("vieweltest sample-frame");
        await wait(450);
        await capture("05-animation", "Animation Showcase", "%");
        await click(5);
        await click(4);
        await click(0);
        await capture("06-async-loading", "Async Showcase", "Loading");
        await wait(3300);
        await click(2);
        await capture("06-async-ready", "Async Showcase", "Profile loaded");
        await click(1);
        await wait(3300);
        await click(2);
        await capture("06-async-error", "Async Showcase", "Request failed");
        await click(3);
        await click(5);
        await capture("07-list", "List", "Morgan");
    }
} finally {
    await client.close();
}
