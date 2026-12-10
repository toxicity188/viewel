import {readFileSync} from "node:fs";
const source=readFileSync(new URL("../../test-plugin/src/main/resources/profile.yml",import.meta.url),"utf8");
const routes=new Map();
for(const match of source.matchAll(/^  (profile|stats|equipment|animation|async|list):\r?\n([\s\S]*?)(?=^  [a-z]+:|$(?![\s\S]))/gm)){
    const buttons=[];
    for(const entry of match[2].matchAll(/^        - (\{.*\})/gm)) {
        const e=JSON.parse(entry[1]); if(e.type==="button" || e.type==="icon-button") buttons[e.index]=e;
    }
    routes.set(match[1],buttons);
}
export function buttonRect(route,index){return routes.get(route)[index];}
export function sceneLeft(widget){return widget.x+(widget.w-352)/2;}
