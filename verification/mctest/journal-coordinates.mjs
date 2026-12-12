import {readFileSync} from "node:fs";
const source=readFileSync(new URL("../../test-plugin/src/main/resources/profile.yml",import.meta.url),"utf8");
const routes=new Map();
for(const match of source.matchAll(/^  (profile|stats|equipment|animation|playback|async|list):\r?\n([\s\S]*?)(?=^  [a-z]+:|$(?![\s\S]))/gm)){
    const buttons=[];
    for(const entry of match[2].matchAll(/^        - (\{.*\})/gm)) {
        const e=JSON.parse(entry[1]); if(e.type==="button" || e.type==="icon-button") buttons[e.index]=e;
    }
    routes.set(match[1],buttons);
}
export function buttonRect(route,index){return routes.get(route)[index];}
export function sceneLeft(widget){return widget.x+(widget.w-352)/2;}

export function journalTitle(snapshot) {
    if (snapshot.screen?.simpleName !== "DialogListDialogScreen") return snapshot.screen?.title ?? null;
    const text = snapshot.widgets.find(widget => widget.class.endsWith("FocusableTextWidget"))?.text ?? "";
    const folio = text.match(/0([1-7])\s*\/\s*07/);
    const titles = [[], ["Player Profile", "플레이어 프로필"], ["Player Stats", "플레이어 능력치"],
        ["Equipment", "장비"], [], ["Equipment Enhancement", "장비 강화", "Animation Showcase", "애니메이션 테스트"], ["Async Showcase", "비동기 테스트"], ["List", "목록"]];
    return titles[Number(folio?.[1] ?? 0)].find(title => text.includes(title)) ?? "";
}
