import assert from "node:assert/strict";
import {readFile} from "node:fs/promises";
import {setTimeout as wait} from "node:timers/promises";
import {fileURLToPath} from "node:url";
import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";

const client=new Client({name:"viewel-failed-download",version:"1"});
await client.connect(new StdioClientTransport({command:process.execPath,args:[fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js",import.meta.url))],env:{MCTEST_PORT:"25599"}}));
async function read(name,args={}) {
  const result=await client.callTool({name,arguments:args});
  assert(!result.isError,result.content[0].text);
  return JSON.parse(result.content[0].text);
}
const command=command=>read("mc_command",{command});
const log=new URL("../../test-plugin/run/logs/latest.log",import.meta.url);
async function offer(subcommand,status) {
  const start=(await readFile(log,"utf8")).length;
  await command("vieweltest "+subcommand);
  for(let i=0;i<60;i++) {
    if((await readFile(log,"utf8")).slice(start).includes("ViewelTester "+status+" ")) return;
    const s=await read("mc_snapshot");
    const yes=s.widgets.find(w=>w.type==="button" && ["Yes","예"].includes(w.text));
    if(yes) await read("mc_click_widget",{id:yes.id});
    await wait(170);
  }
  throw Error("Missing status "+status);
}
try {
  await read("mc_connect",{address:"127.0.0.1:25574",timeoutMs:10000});
  await offer("pack","SUCCESSFULLY_LOADED");
  await command("vieweltest"); await wait(250);
  assert.match((await read("mc_snapshot")).screen.class,/DialogListDialogScreen/);
  await offer("pack-fail","FAILED_DOWNLOAD");
  await command("vieweltest refresh"); await wait(400);
  assert.match((await read("mc_snapshot")).screen.class,/MultiButton/);
  await offer("pack","SUCCESSFULLY_LOADED");
  await command("vieweltest refresh"); await wait(400);
  assert.match((await read("mc_snapshot")).screen.class,/DialogListDialogScreen/);
  console.log("PASS real failed download, native fallback and recovery on the same session");
} finally { await client.close(); }
