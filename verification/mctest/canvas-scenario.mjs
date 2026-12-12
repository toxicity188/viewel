import {buttonRect,journalTitle,sceneLeft} from "./journal-coordinates.mjs";
import assert from "node:assert/strict";
import { mkdir,readFile,writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { setTimeout as delay } from "node:timers/promises";
import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StdioClientTransport } from "@modelcontextprotocol/sdk/client/stdio.js";

const client=new Client({name:"viewel-canvas",version:"1"});
await client.connect(new StdioClientTransport({command:process.execPath,args:[fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js",import.meta.url))],env:{MCTEST_PORT:"25599"}}));
const ko=process.argv.includes("--korean");
const traceLog = new URL("run-26.4/logs/latest.log", import.meta.url);
const tracing = process.argv.includes("--trace");
const title=Object.fromEntries(Object.entries({
  profile:["Player Profile","플레이어 프로필"],stats:["Player Stats","플레이어 능력치"],equipment:["Equipment","장비"],
  rename:["Profile Editor","프로필 편집"],animation:["Equipment Enhancement","장비 강화"],playback:["Animation Showcase","애니메이션 테스트"],
  async:["Async Showcase","비동기 테스트"],list:["List","목록"]
}).map(([id,names])=>[id,names[+ko]]));
const counts={profile:7,stats:3,equipment:3,animation:3,playback:6,async:4,list:3};
async function call(name,args={}) {
  const r=await client.callTool({name,arguments:args});
  if(r.isError) throw Error(r.content[0].text);
  return r.content;
}
async function read(name,args) { return JSON.parse((await call(name,args)).find(p=>p.type==="text").text); }
const snap=()=>read("mc_snapshot");
const command=command=>read("mc_command",{command,ticks:15});
const debug=async()=>(await command("vieweltest debug")).output.map(line=>line.text);
const widget=s=>s.widgets.find(w=>w.class.endsWith("FocusableTextWidget"));
async function screen(route) {
  let s;
  for(let n=0;n<30;n++) {
    s=await snap();
    if(route == null ? !s.screen : journalTitle(s)?.includes(title[route])) return s;
    await delay(100);
  }
  throw Error("Expected "+route+", got "+s.screen?.title);
}
async function point(route,x,y,tool="mc_click") {
  for(let n=0;n<24;n++) {
    const s=await screen(route),w=widget(s),viewport=s.widgets.find(e=>e.type==="container");
    assert(w?.w>=352,"Expected custom glyph canvas in "+route);
    const px=Math.round(sceneLeft(w)+x),py=w.y+4+y;
    const top=Math.max(32,viewport.y),bottom=Math.min(s.guiHeight-32,viewport.y+viewport.h);
    if(py>=top && py<bottom) { await read(tool,{x:px,y:py}); return; }
    await read("mc_scroll",{x:Math.floor(s.guiWidth/2),y:Math.floor(s.guiHeight/2),amount:py<top?3:-3});
    await delay(100);
  }
  throw Error("Cannot scroll to "+route+" "+x+","+y);
}
async function action(route,i,next,edge=false) {
  const r=buttonRect(route,i);
  const offset = tracing ? (await readFile(traceLog)).length : 0;
  await point(route,r.x+(edge?1:r.width/2),r.y+(edge?1:12));
  await delay(180);
  const result = await screen(next);
  if (tracing && next && route !== "rename" && next !== "rename") {
    const lines = (await readFile(traceLog)).subarray(offset).toString();
    const events = [...lines.matchAll(/transition (before|after) (\w+)#(\d+) x=([\d.-]+) y=([\d.-]+) grabbed=(\w+)/g)];
    if (route === next && !events.length) return result;
    assert(events.length >= 2, "Expected client screen trace");
    assert(events.every(e => e[2] === "DialogListDialogScreen" && e[6] === "false"), lines);
    const replacements = events.filter((e,n) => e[1] === "after" && events[n-1]?.[3] !== e[3]).length;
    console.log(`${route}[${i}] to ${next}: ${replacements} replacements, mouse (${events[0][4]},${events[0][5]}) to (${events.at(-1)[4]},${events.at(-1)[5]})`);
  }
  return result;
}
async function shot(name,size) {
  if(!name.startsWith("profile-")) name+="-"+(ko?"ko":"en");
  const dir=new URL("artifacts/canvas/",import.meta.url);
  await mkdir(dir,{recursive:true});
  const r=await call("mc_screenshot",{name,maxSize:size});
  await writeFile(new URL(name+".jpg",dir),Buffer.from(r.find(p=>p.type==="image").data,"base64"));
}
async function nativeButton(label) {
  const s=await snap(); await read("mc_click_widget",{id:s.widgets.find(w=>w.text?.endsWith(label) && w.type==="button").id});
  await delay(200);
}
const body=s=>widget(s)?.text??"";
try {
  await read("mc_connect",{address:"127.0.0.1:25574",timeoutMs:45000});
  await command("gamemode creative");
  await command("vieweltest profile");
  let s=await snap();
  for (let i=0;i<100 && !s.screen?.class.endsWith("DialogListDialogScreen");i++) {
    assert(!s.screen?.class.includes("MultiButton"),"First open fell back to Native before pack readiness");
    const yes=s.widgets.find(w=>w.type==="button" && ["Yes","예"].includes(w.text));
    if(yes) await read("mc_click_widget",{id:yes.id});
    await delay(150);
    s=await snap();
  }
  assert(widget(s)?.w>=352 && s.screen?.class.endsWith("DialogListDialogScreen"),"A single command must open the packed Canvas");
  // The resource reload overlay can still cover the dialog after the screen becomes queryable.
  await delay(2200);
  await shot(ko?"profile-ko":"profile-en",768);
  const initial=(await debug())[0].split(" ")[0];
  await point("profile",14,140);
  await screen("profile");
  await action("profile",0,"stats",true);
  await action("stats",0,"equipment");
  await action("equipment",0,"equipment");
  await delay(450);
  const equipped=await debug();
  assert(equipped.some(s=>s.startsWith("ATTACK state=7.0 live=7.0")),equipped.join("\n"));
  assert(equipped.some(s=>s.startsWith("ARMOR state=8.0 live=8.0")),equipped.join("\n"));
  console.log("Equipment",equipped);
  await shot("equipment-slots",1280);
  await point("equipment",34,69,"mc_hover"); await shot("equipment-tooltip",1280);
  await action("equipment",2,"stats"); assert((await debug())[0].startsWith(initial));
  await action("stats",0,"equipment"); await action("equipment",0,"equipment");
  await action("equipment",2,"stats"); await action("stats",2,"profile");
  await action("profile",2,"rename");
  s=await screen("rename");
  assert(s.widgets.some(w=>w.class.endsWith("FocusableTextWidget")));
  await shot("canvas-form",768);
  const input=s.widgets.find(w=>w.type==="textbox"); assert(input);
  await read("mc_click_widget",{id:input.id}); await read("mc_key",{key:"a",modifiers:["ctrl"]});
  await read("mc_type",{text:"CanvasTester"});
  await command("vieweltest invalidate"); await command("vieweltest refresh"); await delay(400);
  assert((await snap()).widgets.some(w=>w.type==="textbox" && w.text==="CanvasTester"));
  await nativeButton(ko?"저장":"Save");
  assert(body(await screen("profile")).includes("CanvasTester"));
  await action("profile",2,"rename"); await nativeButton(ko?"취소":"Cancel"); await screen("profile");
  await action("profile",2,"rename"); await read("mc_key",{key:"escape"});
  // Escape may reveal the previous screen before the server presents its resumed frame.
  await debug();
  await screen("profile");
  await command("vieweltest fixture");
  await screen("profile");
  const forgeSession = (await debug())[0].split(" ")[0];
  const forgeState = async (level, materials, state) => {
    const lines = await debug();
    assert(lines[0].startsWith(forgeSession));
    assert(lines.some(line => line.includes("level=" + level + ", materials=" + materials) && line.endsWith(state)), lines.join("\n"));
  };
  await action("profile",3,"animation");
  assert(body(await snap()).includes(ko ? "강화 준비 완료" : "Ready to enhance"));
  await shot("enhance-ready",1280);
  await action("animation",0,"animation",true);
  const progress = async () => Number(body(await snap()).match(/(\d+)%/)?.[1]);
  const startPercent = await progress();
  await delay(800);
  const middle = await progress();
  assert(middle > startPercent && middle < 100, `Expected automatic progress, got ${startPercent}, ${middle}`);
  assert(body(await snap()).includes(ko ? "강화 중" : "Forging"));
  await shot("enhance-forging",1280);
  await delay(3200);
  assert.equal(await progress(),100);
  assert(body(await snap()).includes(ko ? "강화 성공" : "Enhancement successful"));
  await forgeState(4,6,"COMPLETED");
  await shot("enhance-success",1280);
  await action("animation",1,"stats");
  assert(body(await snap()).includes(ko ? "공격력 14" : "Attack 14"));
  await shot("enhance-stats",1280);
  await action("stats",2,"animation");
  await action("animation",0,"animation");
  await action("animation",0,"animation");
  await forgeState(4,4,"PLAYING");
  await delay(3200);
  assert(body(await snap()).includes(ko ? "강화 실패" : "Enhancement failed"));
  await forgeState(4,4,"COMPLETED");
  await shot("enhance-failure",1280);
  await action("animation",0,"animation");
  await forgeState(5,2,"PLAYING");
  await action("animation",2,"profile");
  await forgeState(5,2,"absent");
  await action("profile",6,null);
  await delay(3200);
  await screen(null);
  assert.equal((await debug()).length,0);
  await command("vieweltest fixture");
  await action("profile",3,"animation");
  await action("animation",0,"animation");
  await command("vieweltest end");
  await point("animation",90,207);
  await delay(3100);
  assert.equal((await debug()).length,0);
  await read("mc_key",{key:"escape"});
  await screen(null);
  console.log("PASS enhancement, repeated click, shared stats, failure, retry and cleanup");
  await command("vieweltest playback"); await screen("playback"); await shot("animation-start",512);
  const sent = async () => (await debug())[0].match(/sends=(\d+), revision=(\d+)/)[0];
  const generation = await sent();
  const start = Date.now();
  for (let second = 0; second < 4; second++) {
    await delay(Math.max(0, start + second * 1000 - Date.now()));
    await shot("animation-idle-" + second,768);
  }
  assert.equal(await sent(),generation,"Idle playback replaced the dialog");
  await delay(800); await action("playback",4,"playback"); await shot("animation-refresh",512);
  await action("playback",0,"playback"); await shot("animation-paused-0",768);
  const paused = body(await snap());
  assert(paused.includes(ko ? "일시 중단" : "Paused"));
  await delay(1100); await shot("animation-paused-1",768);
  assert.equal(body(await action("playback",4,"playback")),paused,"Refresh advanced paused playback");
  assert(body(await action("playback",0,"playback")).includes(ko ? "재생 중" : "Running"));
  await action("playback",1,"playback"); await action("playback",2,"playback");
  assert(body(await snap()).includes("100%"));
  const stopped = Number((await sent()).match(/sends=(\d+)/)[1]);
  await command("vieweltest refresh");
  assert.equal(Number((await sent()).match(/sends=(\d+)/)[1]),stopped,"Unchanged host refresh replaced the Canvas");
  await action("playback",2,"playback");
  assert.equal(Number((await sent()).match(/sends=(\d+)/)[1]),stopped,"A no-op Stop replaced the Canvas");
  assert(body(await snap()).includes("100%"));
  await action("playback",5,"profile"); await action("profile",4,"async");
  await shot("async-idle",768);
  await action("async",1,"async"); assert(body(await snap()).includes(ko?"불러오는 중":"Loading"));
  await shot("async-loading",768);
  await delay(3400); await action("async",2,"async"); assert(body(await snap()).includes(ko?"오류":"Request failed"));
  await shot("async-error",768);
  await action("async",0,"async"); await delay(3400); await action("async",2,"async");
  assert(body(await snap()).includes(ko?"준비 완료":"Profile loaded"));
  await action("async",0,"async"); await action("async",3,"profile");
  await action("profile",5,"list"); await shot("journal-list",768); await action("list",0,"list");
  for(let i=0;i<3;i++) await action("list",1,"list");
  assert(body(await snap()).includes("Lee")); await action("list",1,"list");
  assert(body(await snap()).includes("Lee")); await action("list",0,"list");
  await action("list",2,"profile"); await action("profile",6,null);
  assert.equal((await debug()).length,0);
  await command("vieweltest"); await screen("profile"); await read("mc_key",{key:"escape"});
  await command("vieweltest invalidate"); await delay(450); await screen(null);
  await read("mc_key",{key:"e"}); await delay(350);
  const inventory=(await snap()).screen.class;
  assert(inventory.includes("InventoryScreen"));
  await command("vieweltest invalidate"); await delay(450);
  assert.equal((await snap()).screen.class,inventory);
  await read("mc_key",{key:"escape"});
  await command("vieweltest"); await screen("profile");
  assert.notEqual((await debug())[0].split(" ")[0],initial);
  assert(!body(await snap()).includes("CanvasTester"));
  await action("profile",6,null);
  await command("vieweltest profile"); await screen("profile");
  await action("profile",2,"rename");
  await command("vieweltest end");
  assert.equal((await debug()).length,0);
  await nativeButton(ko?"저장":"Save");
  await screen(null);
  assert.equal((await debug()).length,0);
  console.log("PASS",ko?"ko_kr":"en_us",initial);
} finally { await client.close(); }
