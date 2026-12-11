import assert from "node:assert/strict";
import {buttonRect, journalTitle, sceneLeft} from "./journal-coordinates.mjs";
import {fileURLToPath} from "node:url";
import {setTimeout as wait} from "node:timers/promises";
import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";

async function connect(port) {
    const client = new Client({name: "viewel-region-test", version: "1"});
    await client.connect(new StdioClientTransport({command: process.execPath, args: [fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js", import.meta.url))], env: {MCTEST_PORT: port}}));
    return {
        client, async read(name, args = {}) {
            const result = await client.callTool({name, arguments: args});
            assert(!result.isError, result.content[0].text);
            return JSON.parse(result.content[0].text);
        }
    };
}

const clients = await Promise.all(["25599", "25600"].map(connect));
const cmd = (c, command) => c.read("mc_command", {command, ticks: 15});
const click = async (c, text) => {
    for (let i = 0; i < 20; i++) {
        const snap = await c.read("mc_snapshot");
        const w = snap.widgets.find(w => w.type === "button" && [text, {"Stats": "능력치", "Equipment": "장비", "Toggle test gear": "테스트 장비 전환", "Back": "뒤로", "Edit name": "이름 편집", "Async data": "비동기 데이터", "Animation": "애니메이션", "Pause / resume": "일시 중단 / 재개", "Load / retry": "로드 / 재시도", "Refresh": "새로 고침"}[text]].includes(w.text));
        if (w) {
            await c.read("mc_click_widget", {id: w.id});
            await wait(350);
            return;
        }
        await c.read("mc_scroll", {x: Math.floor(snap.guiWidth / 2), y: Math.floor(snap.guiHeight / 2), amount: -5});
        await wait(100);
    }
    throw Error(text);
};

async function id(c) {
    const result = await cmd(c, "vieweltest debug");
    const line = result.output.find(l => l.text.includes("SessionDiagnostics"));
    assert(line, JSON.stringify(result));
    return line.text.split(" ")[0];
}

async function counters(client) {
    const report = await cmd(client, "vieweltest debug");
    const line = report.output.find(entry => entry.text.includes("SessionDiagnostics"));
    assert(line, JSON.stringify(report));
    return Object.fromEntries([...line.text.matchAll(/(invalidations|renders|sends)=(\d+)/g)]
        .map(([, key, value]) => [key, Number(value)]));
}

try {
    await Promise.all(clients.map(c => c.read("mc_connect", {address: "127.0.0.1:25573", timeoutMs: 30000})));
    await Promise.all(clients.map(async (c, i) => {
        await cmd(c, "gamemode creative");
        await cmd(c, "tp @s " + (i ? 8192 : 0) + " 110 0");
    }));
    await wait(3500);
    await Promise.all(clients.map(c => cmd(c, "vieweltest preview")));
    let ids = await Promise.all(clients.map(id));
    assert.notEqual(...ids);
    await Promise.all(clients.map(c => click(c, "Stats")));
    await wait(600);
    const before = await Promise.all(clients.map(counters));
    await cmd(clients[0], "vieweltest invalidate");
    await wait(600);
    const after = await Promise.all(clients.map(counters));
    assert.deepEqual(after[0], {
        invalidations: before[0].invalidations + 3,
        renders: before[0].renders + 1,
        sends: before[0].sends
    });
    assert.deepEqual(after[1], before[1]);
    await Promise.all(clients.map(c => click(c, "Equipment")));
    await Promise.all(clients.map(c => click(c, "Toggle test gear")));
    await wait(700);
    await Promise.all(clients.map(c => click(c, "Back")));
    assert.deepEqual(await Promise.all(clients.map(id)), ids);
    await Promise.all(clients.map(c => click(c, "Back")));
    await Promise.all([click(clients[0], "Animation"), click(clients[1], "Async data")]);
    await Promise.all([click(clients[0], "Pause / resume"), click(clients[1], "Load / retry")]);
    await wait(3500);
    await click(clients[1], "Refresh");
    assert((await clients[1].read("mc_snapshot")).widgets.some(w => w.text?.includes("Ready")));
    await Promise.all(clients.map(c => click(c, "Back")));
    async function openContainer(c) {
        await cmd(c, "vieweltest container");
        for (let i = 0; i < 80; i++) {
            const s = await c.read("mc_snapshot");
            if (s.screen?.class.endsWith("ContainerScreen")) return;
            const decline = s.widgets.find(w => w.type === "button" && ["No", "아니요"].includes(w.text));
            if (decline) await c.read("mc_click_widget", {id: decline.id});
            await wait(150);
        }
        throw Error("Container did not open");
    }
    await Promise.all(clients.map(openContainer));
    ids = await Promise.all(clients.map(id));
    const editName = async c => {
        await c.read("mc_click_slot", {index: 31});
        await wait(350);
    };
    const editNames = async () => {
        await Promise.all(clients.map(editName));
        await Promise.all(clients.map(async c => {
            const form = await c.read("mc_snapshot");
            assert(form.screen.class.endsWith("AnvilScreen"), form.screen.class);
            assert(form.widgets.some(w => w.type === "textbox"));
        }));
    };
    await editNames();
    await Promise.all(clients.map(async (c, i) => {
        await c.read("mc_key", {key: "a", modifiers: ["ctrl"]});
        await c.read("mc_type", {text: "Region" + i});
        await wait(250);
        await c.read("mc_click_slot", {index: 2});
    }));
    await wait(650);
    for (const [i, c] of clients.entries()) {
        assert(JSON.stringify((await c.read("mc_snapshot")).container.slots[0].stack.components).includes("Region" + i));
    }
    await cmd(clients[1], "tp @s 16384 110 0");
    await wait(1500);
    await cmd(clients[1], "vieweltest refresh");
    const retired = await cmd(clients[1], "vieweltest debug");
    assert(!retired.output.some(line => line.text.includes("SessionDiagnostics")));
    assert.equal(await id(clients[0]), ids[0]);
    await openContainer(clients[1]);
    const relocated = await id(clients[1]);
    assert.notEqual(relocated, ids[1]);
    ids[1] = relocated;
    await editNames();
    await Promise.all(clients.map(c => c.read("mc_key", {key: "escape"})));
    await wait(600);
    assert.deepEqual(await Promise.all(clients.map(id)), ids);
    if (process.argv.includes("--anvil-shutdown")) {
        const inventory = async c => (await cmd(c, "data get entity @s Inventory")).output.at(-1).text;
        const before = await Promise.all(clients.map(inventory));
        await editNames();
        const first = clients[0];
        await first.read("mc_click_slot", {index: 2});
        await openContainer(first);
        const replacement = await id(first);
        await wait(500);
        assert.notEqual(replacement, ids[0]);
        assert.equal(await id(first), replacement);
        await editName(first);
        await first.read("mc_connect", {address: "127.0.0.1:25573", timeoutMs: 30000});
        await wait(600);
        assert(!(await cmd(first, "vieweltest debug")).output.some(line => line.text.includes("SessionDiagnostics")));
        assert((await clients[1].read("mc_snapshot")).screen.class.endsWith("AnvilScreen"));
        assert.deepEqual(await Promise.all(clients.map(inventory)), before);
        await openContainer(first);
        await editName(first);
        assert((await first.read("mc_snapshot")).screen.class.endsWith("AnvilScreen"));
        console.log("PASS independent submit, Escape, teleport, disconnect and inventory; two editors open for shutdown");
    } else {
        await cmd(clients[1], "vieweltest pack-reload");
        await wait(450);
        assert.equal(await id(clients[0]), ids[0]);
    }
    console.log("PASS independent sessions, equipment, teleport retirement, Anvil submit and Escape", ids);
    if (process.argv.includes("--canvas")) {
        const client = clients[1];
        // The plain-chest check declines the pack for its connection. Use a fresh connection.
        await client.read("mc_connect", {address: "127.0.0.1:25573", timeoutMs: 30000});
        await cmd(client, "vieweltest profile");
        let glyphs;
        for (let attempt = 0; attempt < 80; attempt++) {
            const screen = await client.read("mc_snapshot");
            glyphs = screen.widgets.find(w => w.class.endsWith("FocusableTextWidget") && w.w >= 352);
            if (journalTitle(screen)?.includes("Player Profile") && glyphs) break;
            const accept = screen.widgets.find(w => w.type === "button" && ["Yes", "예"].includes(w.text));
            if (accept) await client.read("mc_click_widget", {id: accept.id});
            await wait(150);
        }
        assert(glyphs, "Expected applied journal font and a Canvas text body");
        const stats = buttonRect("profile", 0);
        for (let attempt = 0; attempt < 20; attempt++) {
            const view = await client.read("mc_snapshot");
            if (journalTitle(view)?.includes("Player Stats")) break;
            const body = view.widgets.find(w => w.class.endsWith("FocusableTextWidget"));
            const viewport = view.widgets.find(w => w.type === "container");
            const x = Math.round(sceneLeft(body) + stats.x + stats.width / 2);
            const y = body.y + 4 + stats.y + 12;
            if (y >= Math.max(32, viewport.y) && y < Math.min(view.guiHeight - 32, viewport.y + viewport.h)) {
                await client.read("mc_click", {x, y});
            } else {
                await client.read("mc_scroll", {x: Math.floor(view.guiWidth / 2), y: Math.floor(view.guiHeight / 2), amount: y < viewport.y ? 3 : -3});
            }
            await wait(150);
        }
        assert(journalTitle(await client.read("mc_snapshot"))?.includes("Player Stats"));
        console.log("PASS Folia Canvas pack and Stats glyph click");
    }
    if (process.argv.includes("--timeout")) {
        // Poll logical diagnostics. The native dialog can still be visible after expiration.
        const deadline = Date.now() + 330_000;
        for (; ;) {
            const reports = await Promise.all(clients.map(c => cmd(c, "vieweltest debug")));
            if (reports.every(report => !report.output.some(line => line.text.includes("SessionDiagnostics")))) break;
            assert(Date.now() < deadline, "Sessions exceeded their 6,000-tick lifetime");
            await wait(5_000);
        }
        await cmd(clients[0], "vieweltest preview");
        assert.notEqual(await id(clients[0]), ids[0]);
        console.log("PASS both session timers expired and a new session opened");
    }
} finally {
    await Promise.all(clients.map(c => c.client.close()));
}
