// Run immediately after canvas-scenario on the isolated client with the bundled journal loaded.
import assert from "node:assert/strict";
import {access, cp, readFile, writeFile} from "node:fs/promises";
import {setTimeout as wait} from "node:timers/promises";
import {fileURLToPath} from "node:url";
import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";

const source=new URL("../../test-plugin/src/main/resources/journal/",import.meta.url);
const data=new URL("../../test-plugin/run/plugins/ViewelTest/journal/",import.meta.url);
try { await access(data); } catch (error) {
  if (error.code!=="ENOENT") throw error;
  await cp(source,data,{recursive:true,errorOnExist:true,force:false});
}
const manifest=new URL("assets.yml",data);
const original=await readFile(manifest);
assert.deepEqual(original,await readFile(new URL("assets.yml",source)),"A different catalog already exists");
const client=new Client({name:"viewel-pack-reload",version:"1"});
await client.connect(new StdioClientTransport({command:process.execPath,args:[fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js",import.meta.url))],env:{MCTEST_PORT:"25599"}}));
async function read(name,args={}) {
  const result=await client.callTool({name,arguments:args});
  assert(!result.isError,result.content[0].text);
  return JSON.parse(result.content[0].text);
}
const command=command=>read("mc_command",{command});
const log=new URL("../../test-plugin/run/logs/latest.log",import.meta.url);
async function reload() {
  const start=(await readFile(log,"utf8")).length;
  await command("vieweltest pack-reload");
  for(let i=0;i<60;i++) {
    const entries=(await readFile(log,"utf8")).slice(start);
    const offered=entries.match(/Journal pack ([0-9a-f]{40}) \(/)?.[1];
    if(offered && entries.includes("ViewelTester SUCCESSFULLY_LOADED "+offered)) return;
    const snapshot=await read("mc_snapshot");
    const yes=snapshot.widgets.find(w=>w.type==="button" && ["Yes","예"].includes(w.text));
    if(yes) await read("mc_click_widget",{id:yes.id});
    await wait(150);
  }
  throw Error("Missing matching successful load status");
}
async function check(type) {
  await wait(200);
  assert.match((await read("mc_snapshot")).screen.class,new RegExp(type));
}
try {
  await command("vieweltest"); await check("DialogListDialogScreen");
  let themedMenu;
  try {
    await writeFile(manifest,original.toString().replace("57607","57606"));
    await command("vieweltest pack-reload"); await command("vieweltest"); await check("DialogListDialogScreen");
    await writeFile(manifest,original.toString().replace("57607","58015"));
    await reload();
    await command("vieweltest refresh"); await check("MultiButton");
    await command("vieweltest"); await check("DialogListDialogScreen");
    await command("vieweltest container"); await check("ContainerScreen");
    await read("mc_click_slot", {index:27});
    await wait(500);
    const themed = await read("mc_snapshot");
    assert(["Equipment","장비"].some(title => themed.screen.title.endsWith(title)));
    assert(/[\uE000-\uF8FF]/u.test(themed.screen.title));
    themedMenu = themed.container.containerId;
  } finally {
    await writeFile(manifest,original);
    await reload();
  }
  await wait(850);
  const plain = await read("mc_snapshot");
  assert(plain.screen.class.endsWith("ContainerScreen"));
  assert(!/[\uE000-\uF8FF]/u.test(plain.screen.title));
  assert.notEqual(plain.container.containerId, themedMenu);
  await command("vieweltest refresh");
  assert.equal((await read("mc_snapshot")).container.containerId, plain.container.containerId);
  await command("vieweltest container"); await check("ContainerScreen");
  assert(/[\uE000-\uF8FF]/u.test((await read("mc_snapshot")).screen.title));
  console.log("PASS chest shed its retired font revision and kept its plain menu across refresh");
  console.log("PASS invalid candidate preserved Canvas, old session used native, new session used changed mapping");
} finally { await client.close(); }
