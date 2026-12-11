import assert from "node:assert/strict";
import {mkdir, writeFile} from "node:fs/promises";
import {fileURLToPath} from "node:url";
import {setTimeout as wait} from "node:timers/promises";
import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";

const korean = process.argv.includes("--korean");
const journalTitle = korean ? "캐릭터 기록" : "Character Journal";
const equipmentTitle = korean ? "장비" : "Equipment";
const client = new Client({name: "viewel-container", version: "1"});
await client.connect(new StdioClientTransport({
    command: process.execPath,
    args: [fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js", import.meta.url))],
    env: {MCTEST_PORT: "25599"}
}));

async function call(name, args = {}) {
    const result = await client.callTool({name, arguments: args});
    assert(!result.isError, result.content[0].text);
    return result.content;
}
const read = async (name, args) => JSON.parse((await call(name, args))[0].text);
const command = command => read("mc_command", {command, ticks: 12});
const click = (index, clickType = "PICKUP", button = 0) => read("mc_click_slot", {index, clickType, button});
const snap = () => read("mc_snapshot");
const session = async () => (await command("vieweltest debug")).output[0]?.text.split(" ")[0];
const inventory = async () => (await command("data get entity @s Inventory")).output.at(-1).text;
const slot = (snapshot, index) => snapshot.container.slots.find(slot => slot.index === index);
const item = (snapshot, index) => slot(snapshot, index)?.item;
const gauge = snapshot => Number(JSON.stringify(slot(snapshot, 12)?.stack?.components ?? {}).match(/Gauge (\d+)/)?.[1]);

async function until(test) {
    for (let attempt = 0; attempt < 40; attempt++) {
        const value = await snap();
        if (test(value)) return value;
        await wait(100);
    }
    throw Error("Unexpected screen: " + JSON.stringify((await snap()).screen));
}

try {
    await command("vieweltest container");
    const start = await until(s => s.screen?.title.endsWith(journalTitle));
    const original = await inventory();
    const owner = await session();
    assert(owner);
    const next = await until(s => item(s, 16) !== item(start, 16));
    assert.equal(start.container.containerId, next.container.containerId);
    assert.deepEqual(start.container.slots.filter(s => s.index !== 16), next.container.slots.filter(s => s.index !== 16));
    await wait(10500); // Let debug chat fade before capturing the inventory.
    const shot = await call("mc_screenshot", {name: "container-profile", maxSize: 768});
    const dir = new URL("artifacts/container/", import.meta.url);
    await mkdir(dir, {recursive: true});
    await writeFile(new URL(korean ? "profile-ko.jpg" : "profile-en.jpg", dir), Buffer.from(shot.find(part => part.type === "image").data, "base64"));

    for (const [kind, button] of [["QUICK_MOVE", 0], ["SWAP", 2], ["SWAP", 40], ["PICKUP_ALL", 0], ["THROW", 0]]) {
        await click(4, kind, button);
    }
    await click(4);
    await wait(200);
    const protectedView = await snap();
    assert.equal(protectedView.container.carried, null);
    assert.equal(item(protectedView, 4), "minecraft:player_head");
    assert.equal(await inventory(), original);

    await command("item replace entity @s player.cursor with minecraft:paper 4");
    try {
        await until(s => s.container.carried?.count === 4);
        await click(-999, "QUICK_CRAFT", 0);
        await click(0, "QUICK_CRAFT", 1);
        await click(1, "QUICK_CRAFT", 1);
        await click(-999, "QUICK_CRAFT", 2);
        await wait(250);
        const dragged = await snap();
        assert.equal(dragged.container.carried.count, 4);
        assert.equal(item(dragged, 0), undefined);
        assert.equal(item(dragged, 1), undefined);
    } finally {
        await command("item replace entity @s player.cursor with minecraft:air");
    }

    await click(27);
    const equipment = await until(s => s.screen?.title.endsWith(equipmentTitle));
    await click(18);
    const equipped = await until(s => item(s, 10) !== item(equipment, 10));
    assert.equal(equipment.container.containerId, equipped.container.containerId);
    await click(18);
    await until(s => item(s, 10) === item(equipment, 10));
    await click(26);
    await until(s => s.screen?.title.endsWith(journalTitle));
    assert.equal(await session(), owner);
    assert.equal(await inventory(), original);
    await command("vieweltest foreign");
    await command("vieweltest invalidate");
    await wait(850);
    assert.equal((await snap()).screen.title, "Foreign inventory");
    assert.equal(await session(), undefined);
    await command("vieweltest container");
    await until(s => s.screen?.title.endsWith(journalTitle));
    await read("mc_key", {key: "escape"});
    await wait(550);
    assert.equal(await session(), undefined);
    assert.equal(await inventory(), original);
    await command("vieweltest container-probe");
    const probe = await until(s => s.screen?.title.endsWith("Probe 0"));
    const intermediate = await until(s => gauge(s) > 0 && gauge(s) < 100);
    assert.equal(intermediate.container.containerId, probe.container.containerId);
    const completed = await until(s => gauge(s) === 100);
    assert.equal(completed.container.containerId, probe.container.containerId);
    const probeOwner = await session();
    await command("vieweltest burst");
    const renamed = await until(s => s.screen?.title.endsWith("Probe 8"));
    assert.notEqual(renamed.container.containerId, probe.container.containerId);
    await command("vieweltest refresh");
    assert.equal((await snap()).container.containerId, renamed.container.containerId);

    await click(4);
    await wait(650);
    const rejected = await snap();
    assert.equal(rejected.container.containerId, renamed.container.containerId);
    assert.equal(item(rejected, 4), "minecraft:player_head");
    assert((await command("vieweltest debug")).output.some(line => line.text.includes("lastError=java.lang.IllegalArgumentException")));
    await click(27);
    await until(s => s.screen?.title.endsWith(equipmentTitle));
    assert.equal(await session(), probeOwner);

    await command("vieweltest container-probe");
    await until(s => s.screen?.title.endsWith("Probe 0"));
    const clickOwner = await session();
    await wait(650);
    await click(27); // The fixture requests a title-changing refresh in this click transaction.
    await until(s => s.screen?.title.endsWith(equipmentTitle));
    assert.equal(await session(), clickOwner);
    await click(26); // One Back must return to the probe even when its old submission is replayed.
    await until(s => s.screen?.title.endsWith("Probe 99"));
    await read("mc_key", {key: "escape"});
    console.log("PASS tween midpoint and endpoint in the same menu, title replacement, atomic invalid frame and deferred click");
    console.log("PASS container animation, stable menu ID, equipment updates, slot protection, navigation, replacement and Escape");
} finally {
    await client.close();
}
