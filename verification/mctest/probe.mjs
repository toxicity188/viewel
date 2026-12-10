import {Client} from "@modelcontextprotocol/sdk/client/index.js";
import {StdioClientTransport} from "@modelcontextprotocol/sdk/client/stdio.js";
import {mkdir, writeFile} from "node:fs/promises";
import {fileURLToPath} from "node:url";

// Drive the installed stdio bridge even when the IDE has not refreshed its MCP catalog.
const bridge = new URL("node_modules/mctest-mcp/dist/index.js", import.meta.url);
const client = new Client({name: "viewel-client-check", version: "1"});
await client.connect(new StdioClientTransport({
    command: process.execPath, args: [fileURLToPath(bridge)],
    env: {MCTEST_PORT: process.env.VIEWEL_MC_PORT ?? "25599"}
}));
try {
    const name = process.argv[2] ?? "mc_snapshot";
    const result = await client.callTool({name, arguments: JSON.parse(process.env.VIEWEL_MC_ARGS ?? process.argv[3] ?? "{}")});
    for (const entry of result.content) {
        if (entry.type === "text") console.log(entry.text);
        if (entry.type === "image") {
            const dir = new URL("artifacts/", import.meta.url);
            await mkdir(dir, {recursive: true});
            const file = new URL(`preview-${Date.now()}.${entry.mimeType === "image/png" ? "png" : "jpg"}`, dir);
            await writeFile(file, Buffer.from(entry.data, "base64"));
            console.log(fileURLToPath(file));
        }
    }
    if (result.isError) process.exitCode = 1;
} finally {
    await client.close();
}
