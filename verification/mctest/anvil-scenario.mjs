import assert from "node:assert/strict";
import {fileURLToPath} from "node:url";
import {setTimeout as wait} from "node:timers/promises";
import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";


const client = new Client({name: "viewel-anvil", version: "1"});
await client.connect(new StdioClientTransport({command: process.execPath, args: [fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js", import.meta.url))], env: {MCTEST_PORT: "25599"}}));

async function read(name, args = {}) {
    const r = await client.callTool({name, arguments: args});
    assert(!r.isError, r.content[0].text);
    return JSON.parse(r.content[0].text);
}

const snap = () => read("mc_snapshot");
const command = command => read("mc_command", {command, ticks: 12});
const inventory = async () => (await command("data get entity @s Inventory")).output.at(-1).text;

async function openEditor() {
    await read("mc_click_slot", {index: 31});
    await wait(450);
    assert((await snap()).screen.class.endsWith("AnvilScreen"));
}

async function type(value) {
    const box = (await snap()).widgets.find(w => w.type === "textbox");
    await read("mc_click_widget", {id: box.id});
    await read("mc_key", {key: "a", modifiers: ["ctrl"]});
    if (value) await read("mc_type", {text: value}); else await read("mc_key", {key: "backspace"});
    await wait(200);
}

try {
    await command("vieweltest container");
    const before = await inventory();
    const owner = (await command("vieweltest debug")).output[0].text.split(" ")[0];
    await openEditor();
    const experience = async () => (await command("data get entity @s XpTotal")).output.at(-1).text;
    const xp = await experience();
    for (const [clickType, button] of [["QUICK_MOVE", 0], ["SWAP", 2], ["SWAP", 40], ["PICKUP_ALL", 0]]) {
        await read("mc_click_slot", {index: 0, clickType, button});
        assert((await snap()).screen.class.endsWith("AnvilScreen"));
    }
    await type("Unsent");
    await command("vieweltest invalidate");
    await command("vieweltest refresh");
    await wait(500);
    assert((await snap()).widgets.some(w => w.type === "textbox" && w.text === "Unsent"));
    assert.equal(await experience(), xp);
    assert((await command("vieweltest debug")).output[0].text.startsWith(owner));
    for (const invalid of ["", "12345678901234567"]) {
        await type(invalid);
        await read("mc_click_slot", {index: 2});
        await wait(350);
        assert((await snap()).screen.class.endsWith("AnvilScreen"));
    }
    await type("1234567890123456");
    await read("mc_click_slot", {index: 2});
    await wait(600);
    assert(JSON.stringify((await snap()).container.slots[0].stack.components).includes("1234567890123456"));
    await openEditor();
    const name = "한글<red>별명";
    await type(name);
    await read("mc_click_slot", {index: 2});
    await wait(600);
    assert(JSON.stringify((await snap()).container.slots[0].stack.components).includes(name));
    await openEditor();
    assert((await snap()).widgets.some(w => w.type === "textbox" && w.text === name));
    assert((await command("vieweltest debug")).output[0].text.startsWith(owner));
    await type("Discard");
    await read("mc_key", {key: "escape"});
    await wait(500);
    assert(JSON.stringify((await snap()).container.slots[0].stack.components).includes(name));
    assert.equal(await inventory(), before);
    await openEditor();
    await command("vieweltest container");
    await wait(500);
    assert(!JSON.stringify((await snap()).container.slots[0].stack.components).includes(name));
    assert.equal(await inventory(), before);
    await openEditor();
    await read("mc_connect", {address: "127.0.0.1:25574", timeoutMs: 45000});
    await wait(500);
    const debug = await command("vieweltest debug");
    assert(!debug.output.some(line => line.text.includes(" live=")));
    assert.equal(await inventory(), before);
    console.log("PASS invalid input retry, 16-unit boundary, Unicode literal submit, cancel, repeated edit, session replacement, disconnect and inventory conservation");
} finally {
    await client.close();
}
