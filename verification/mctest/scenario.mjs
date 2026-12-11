import assert from "node:assert/strict";
import { mkdir, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { setTimeout as wait } from "node:timers/promises";
import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StdioClientTransport } from "@modelcontextprotocol/sdk/client/stdio.js";

const client = new Client({name:"viewel-scenario",version:"1"});
const artifacts = new URL("artifacts/",import.meta.url);
await mkdir(artifacts,{recursive:true});
await client.connect(new StdioClientTransport({command:process.execPath,args:[
  fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js",import.meta.url))
],env:{MCTEST_PORT:"25599"}}));
async function tool(name,args={}) {
  const r = await client.callTool({name,arguments:args});
  if (r.isError) throw Error(r.content[0].text);
  return r.content;
}
async function read(name,args={}) {
  const parts = await tool(name,args);
  return JSON.parse(parts.find(x=>x.type==="text").text);
}
const snapshot = () => read("mc_snapshot");
const command = command => read("mc_command",{command,ticks:15});
async function shot(name,maxSize) {
  const result = await tool("mc_screenshot",{name,maxSize});
  await writeFile(new URL(name+".jpg",artifacts),Buffer.from(result.find(x=>x.type==="image").data,"base64"));
}
async function screen(title) {
  let s;
  for (let i=0;i<25;i++) {
    s=await snapshot();
    if ((s.screen?.title ?? null)===title) return s;
    await wait(100);
  }
  throw Error("Expected "+title+", saw "+JSON.stringify(s.screen));
}
async function click(label,title) {
  for (let i=0;i<22;i++) {
    const s=await snapshot();
    const button=s.widgets.find(w=>w.text===label && w.visible && w.active && w.y+w.h/2<s.guiHeight-10);
    if (button) {
      await read("mc_click_widget",{id:button.id});
      await wait(160);
      return screen(title);
    }
    await read("mc_scroll",{x:Math.floor(s.guiWidth/2),y:Math.floor(s.guiHeight/2),amount:-4});
  }
  throw Error("Missing button: "+label);
}
const lines = s => s.widgets.map(w=>w.text);
const debug = async () => {
  const lines = (await command("vieweltest debug")).output.map(entry=>entry.text);
  const diagnostics = lines.findIndex(line=>line.includes("SessionDiagnostics"));
  return diagnostics < 0 ? [] : lines.slice(diagnostics);
};
const start = async () => { await command("vieweltest preview"); return screen("Player Profile"); };
async function clearDraft() {
  const input=(await snapshot()).widgets.find(w=>w.type==="textbox");
  await read("mc_click_widget",{id:input.id});
  await read("mc_key",{key:"a",modifiers:["ctrl"]});
  await read("mc_key",{key:"backspace"});
}
try {
  const port = process.env.VIEWEL_SERVER_PORT ?? "25573";
  await read("mc_connect",{address:"127.0.0.1:"+port,timeoutMs:30000});
  if (process.argv.includes("--korean")) {
    await command("vieweltest preview");
    const profile=await screen("플레이어 프로필");
    assert(lines(profile).includes("닫기"));
    await shot("profile-ko",768);
    const sends=async () => Number(/sends=(\d+)/.exec((await debug())[0])[1]);
    await wait(400);
    const baseline=await sends();
    await command("vieweltest burst");
    assert.equal(await sends(),baseline+1);
    await wait(400);
    await command("vieweltest refresh");
    assert.equal(await sends(),baseline+2);
    await click("능력치","플레이어 능력치");
    await click("장비","장비");
    await click("뒤로","플레이어 능력치");
    await click("뒤로","플레이어 프로필");
    await click("애니메이션","애니메이션 테스트");
    await click("다시 시작","애니메이션 테스트");
    const tickOf=s=>Number(/(\d+) ticks/.exec(lines(s).find(t=>t.startsWith("프레임 ")))[1]);
    const prior=tickOf(await click("새로 고침","애니메이션 테스트"));
    await click("능력치 확인","플레이어 능력치");
    await wait(1800);
    const resumed=tickOf(await click("뒤로","애니메이션 테스트"));
    assert((resumed-prior+160)%160<25,`Frame clock advanced from ${prior} to ${resumed} across suspension`);
    await click("다시 시작","애니메이션 테스트");
    const sequence=[];
    for (let i=0;i<35;i++) {
      const s=await click("새로 고침","애니메이션 테스트");
      const value=lines(s).find(t=>t.startsWith("프레임 "));
      const [,index,tick]=/프레임 (\d) \/ 8\s+·\s+(\d+) ticks/.exec(value);
      assert.equal(+index,Math.floor(+tick/10)%8+1);
      const previous=sequence.at(-1)?.[0];
      sequence.push([+tick,+index]);
      if (previous !== undefined && +tick<previous) break;
      await wait(150);
    }
    assert(sequence.at(-1)[0]<sequence.at(-2)[0],"Expected a completed loop");
    assert(new Set(sequence.map(([,i])=>i)).size>=3);
    const stopped=lines(await click("종료","애니메이션 테스트"));
    assert(stopped.some(t=>t.includes("100%")));
    await shot("animation-ko-end",512);
    await click("뒤로","플레이어 프로필");
    await click("이름 편집","프로필 편집");
    await clearDraft();
    await read("mc_type",{text:"테스트별명"});
    await click("저장","플레이어 프로필");
    assert(lines(await snapshot()).some(t=>t.includes("테스트별명")));
    await click("닫기",null);
    assert.equal((await debug()).length,0);
    console.log("PASS Korean profile, navigation, editor, close and timeline", {prior,resumed,burstSends:1,sequence});
  } else {
  await start();
  await wait(1200);
  const counters = async () => {
    const value=(await debug())[0];
    return Object.fromEntries([...value.matchAll(/(invalidations|renders|sends)=(\d+)/g)].map(m=>[m[1],Number(m[2])]));
  };
  const original=await counters();
  await command("vieweltest invalidate");
  await wait(550);
  const merged=await counters();
  assert.equal(merged.invalidations-original.invalidations,3);
  assert.equal(merged.renders-original.renders,1);
  assert.equal(merged.sends,original.sends);
  await command("vieweltest refresh");
  assert.equal((await counters()).sends,original.sends);
  console.log("Coalesced invalidations and identical refresh",original,merged);
  await shot("profile",768);
  const first=await debug();
  const id=first[0].split(" ")[0];
  console.log("Profile",id);
  await click("Stats","Player Stats");
  const before=await debug();
  await click("Equipment","Equipment");
  const gear=await debug();
  assert(gear[0].startsWith(id));
  await click("Toggle test gear","Equipment");
  await wait(500);
  const after=await debug();
  console.log("Stats before",before,"Equipment after",after);
  assert(after.some(v=>v.startsWith("ARMOR ") && v!==before.find(b=>b.startsWith("ARMOR "))));
  await click("Back","Player Stats");
  assert.equal((await debug())[0].split(" ")[0],id);
  await shot("stats-equipped",768);
  await click("Equipment","Equipment");
  const item=(await snapshot()).widgets.find(w=>w.text.includes("Diamond Sword"));
  assert(item,"Expected equipped sword");
  await read("mc_hover",{x:item.x+item.w/2,y:item.y+item.h/2});
  await shot("equipment-tooltip",1280);
  await click("Toggle test gear","Equipment");
  await click("Back","Player Stats");
  await click("Back","Player Profile");
  assert((await debug())[0].startsWith(id));
  await click("Edit name","Profile Editor");
  await clearDraft();
  await click("Cancel","Player Profile");
  await click("Edit name","Profile Editor");
  await clearDraft();
  await read("mc_type",{text:"TestAlias"});
  await command("item replace entity @s armor.head with minecraft:leather_helmet");
  await wait(600);
  assert((await snapshot()).widgets.some(w=>w.type==="textbox" && w.text==="TestAlias"));
  await click("Save","Player Profile");
  assert(lines(await snapshot()).some(t=>t.includes("TestAlias")));
  await command("item replace entity @s armor.head with minecraft:air");
  await click("Animation","Animation Showcase");
  await shot("animation-start",512);
  await wait(850);
  const frame=lines(await click("Refresh","Animation Showcase"));
  await shot("animation-refresh",512);
  await click("Pause / resume","Animation Showcase");
  const paused=lines(await snapshot());
  await wait(650);
  assert.deepEqual(lines(await click("Refresh","Animation Showcase")),paused);
  await click("Pause / resume","Animation Showcase");
  await wait(650);
  console.log("Animation samples",frame,lines(await click("Refresh","Animation Showcase")));
  await click("Stop","Animation Showcase");
  assert(lines(await snapshot()).some(t=>t.includes("100%")));
  await click("Back","Player Profile");
  await click("Async data","Async Showcase");
  await click("Simulate failure","Async Showcase");
  assert(lines(await snapshot()).includes("Loading…"));
  await wait(3300);
  assert(lines(await click("Refresh","Async Showcase")).some(t=>t.startsWith("Error")));
  await click("Load / retry","Async Showcase");
  await wait(3300);
  assert(lines(await click("Refresh","Async Showcase")).includes("Ready"));
  await click("Load / retry","Async Showcase");
  await click("Back","Player Profile");
  await start();
  const replacement=(await debug())[0].split(" ")[0];
  assert.notEqual(replacement,id);
  await wait(3300);
  assert(!lines(await screen("Player Profile")).some(t=>t.includes("TestAlias")));
  await read("mc_key",{key:"escape"});
  await command("item replace entity @s armor.head with minecraft:leather_helmet");
  await wait(500); await screen(null);
  await read("mc_key",{key:"e"});
  const inventory=(await screen("Crafting")).screen;
  assert(inventory?.class.includes("Inventory"));
  await command("item replace entity @s armor.head with minecraft:air");
  await wait(500);
  assert.equal((await snapshot()).screen.class,inventory.class);
  console.log("PASS",id,replacement,inventory.class);
  }
} finally { await client.close(); }
