# Client testing with MCTest

The primary fixture runs Paper 26.4 build 58, Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.3+26.4 and the released MCTest Fabric 26.4.0.1 with stdio bridge 0.4.0. Use JDK 25 and Node 22 or newer. A separate native fixture uses Paper 26.3 build 273, matching client, Fabric API 0.169.0+26.3 and MCTest Fabric 26.3.0.4.

## README showcase

The [Profile and gallery](../README.md#showcase) use original Minecraft 26.4 screenshots from the loopback fixture at `20876e2` on Paper 26.4 build 64, Fabric MCTest 26.4.0.1, English, GUI scale 2. The journal pack reported `SUCCESSFULLY_LOADED` with SHA-1 `6a35c58c49d0bfcf4769203dd51ba68d0ed248b1`. The demo hides the idle Dialog warning and enables the focus shader.

- At 1000 × 710, `/vieweltest fixture` showed the sample profile. Selecting **Enhance** and confirming once showed 50% forge progress, then success at +4 without another click.
- At 704 × 500, `/vieweltest container` opened the four-row journal. Selecting the name tag in slot 31 opened the Anvil editor. In `/vieweltest raster`, **Move player** changed Marker 0 to Marker 3.

The captures below retain the layouts and settings of their original test runs.

## Canvas on 26.4

Install the bridge as described below. Use `test-plugin/run/canvas.properties` containing `server-ip=127.0.0.1`, `server-port=25574`, `online-mode=false`, `enable-query=false` and `enable-rcon=false` for the disposable offline identity. Use the existing instance EULA only after accepting it yourself. Run the following commands in separate terminals:

```powershell
.\gradlew.bat -Pcanvas26_4 :test-plugin:runServer
.\gradlew.bat -p verification/mctest -Pcanvas26_4 runClient
node verification/mctest/canvas-scenario.mjs
```

Grant `ViewelTester` operator privileges only on this isolated loopback server. For the second run close the client, set `lang:ko_kr` and `guiScale:2` in `verification/mctest/run-26.4/options.txt`, relaunch and pass `--korean` to the scenario. The runs used 1280×720, English automatic GUI scale and Korean scale 2. The scenario checks structured widgets, sends GUI-coordinate clicks and reads authoritative debug output. Screenshot sizes are 768 for a profile, 512 for animation sampling and 1280 for equipment detail.

Both locale runs passed the seven-route scenario. On a fresh connection the default command offers the current journal ZIP and waits for its successful load before opening Canvas. A locally selected or cached ZIP alone cannot confirm the revision to the server. Declining the offer leaves the journal closed. Use `/vieweltest preview` to test the renderer with current readiness, including Native when the pack is unavailable. This fixture serves packs on loopback for a client on the same machine. The server recorded both glyph-probe callbacks at separate positions. Toggling the demo sword and chestplate produced attack 7.0 and armor 8.0 in both live attributes and state. Returning to Stats retained the session UUID. The native editor saved a new display name and supported cancellation. Animation controls, async error/retry, pagination boundaries, close and Escape followed by invalidation were exercised. A second English run at 1024×600 and GUI scale 2 preserved an unsubmitted input through invalidation, left the vanilla inventory visible, and opened a fresh session without the previous nickname. The screenshots show actual rendered frames. These samples do not measure flicker duration or demonstrate continuous animation. Screen replacement by a distinct third-party plugin remains untested.

Run `node verification/mctest/pack-reload.mjs` immediately after the scenario. A duplicate codepoint failed candidate compilation and left the old Canvas usable. Changing the attack sprite's codepoint produced revision `e2077c923947a33c408698af49d9924b3fe64b44` (16,471 bytes). The test waited for the matching Paper success event, refreshed the old session to Native and opened a new Canvas session. It restored the original manifest and verified reapplication. Clients may automatically accept a previously approved server pack.

The original 26.4 journal ZIP is 16,469 bytes, SHA-1 `3efed547fd63545263c4ae4f6bfe84a661da04ef`. It contains one font, 51 bitmap providers with 66 bitmap glyphs and one space provider with 20 signed advances. Its 53 entries include standalone metadata. The demonstration server writes this archive to its plugin data directory.

Run `node verification/mctest/pack-failure.mjs` for the HTTP failure path. The fixture opens the packed profile, requests an unserved loopback URL for its own pack UUID, observes `FAILED_DOWNLOAD` on Paper, then explicitly refreshes to Native. After the real ZIP loads successfully another explicit refresh restores Canvas in the same session.

[English profile](screenshots/profile-en.jpg) · [Korean profile](screenshots/profile-ko.jpg) · [Equipment hover](screenshots/equipment-tooltip.jpg) · [Animation on entry](screenshots/animation-start-en.jpg) · [Animation after refresh](screenshots/animation-refresh-en.jpg)

After the English tests and capture finished, one Windows client process exited with `EXCEPTION_ACCESS_VIOLATION` in `nvoglv64.dll`. The Paper server stayed online. After relaunch the Korean seven-route run and the failed-download recovery both passed. The native crash's cause is unresolved.

## Bitmap boundary on 26.4

The 26.4 client bytecode declares a 256-pixel `FontTexture.SIZE`. Its bitmap provider divides JSON height by source cell height and calculates the advance from the scaled rightmost nontransparent source column. The test below checks the rendered pixels separately.

1. Run `java verification/mctest/FontBoundary.java verification/mctest/run-26.4/resourcepacks/viewel-glyph-boundary.zip`. Enable the local fixture in the client resource-pack menu and reconnect. It includes intentionally oversized control glyphs and is independent of the journal and its published artifacts.
2. In a native plain-message dialog display U+E800 through U+E804, in order, using font `viewel_test:boundary`. Each glyph contains an 8×8 marker in a distinct color. Save the original MCTest screenshot as `font-boundary.png`.
3. Run `java verification/mctest/FontBoundary.java measure docs/screenshots/font-boundary.png` to repeat the color assertions on the [original PNG](screenshots/font-boundary.png).

For step 2, send the actual characters through the stdio bridge with PowerShell:

```powershell
$glyphs = -join (0xe800..0xe804 | ForEach-Object { [char]$_ })
$dialog = 'dialog show @s {type:"minecraft:notice",title:"Boundary",body:{type:"minecraft:plain_message",contents:{text:"' + $glyphs + '",font:"viewel_test:boundary"}}}'
$env:VIEWEL_MC_ARGS = @{command=$dialog} | ConvertTo-Json -Compress
node verification/mctest/probe.mjs mc_command
$env:VIEWEL_MC_ARGS = '{"name":"font-boundary","maxSize":768}'
node verification/mctest/probe.mjs mc_screenshot
```

| Source cell | Display height | Exact marker pixels in original capture |
| --- | ---: | ---: |
| 128×128 | 512 | 1664 |
| 256×256 | 512 | 832 |
| 512×512 | 128 | 0 |
| 256×257 | 256 | 0 |
| 257×256 | 256 | 0 |

The count measures visible marker coverage in this dialog at GUI scale 2. It does not measure total glyph area. A separate compiler test emits a 512×256 PNG atlas containing two legal 256×256 cells.

## Local setup

From the repository root on Windows:

```powershell
npm.cmd ci --prefix verification/mctest --ignore-scripts
codex.cmd mcp add mctest --env MCTEST_PORT=25599 -- (Get-Command node.exe).Source (Resolve-Path verification/mctest/node_modules/mctest-mcp/dist/index.js).Path
codex.cmd mcp get mctest
.\gradlew.bat -p verification/mctest runClient
```

Register the bridge once. Start a new agent session if its tools do not appear. The included SDK client also talks to the installed stdio server from an existing terminal:

```powershell
node verification/mctest/probe.mjs mc_snapshot
```

The mod listens on 127.0.0.1:25599. The Paper server has no MCTest mod. Use Paper's console for authoritative state. The following server profile uses an isolated development identity and a separate world. Keep it on loopback. On first setup create the settings before starting the server:

```powershell
$run = 'test-plugin/run-mctest-26.3'
New-Item -ItemType Directory -Force $run | Out-Null
if (!(Test-Path "$run/server.properties")) {
    Set-Content "$run/server.properties" @('server-ip=127.0.0.1','server-port=25573','online-mode=false','enable-rcon=false','enable-query=false')
}
.\gradlew.bat :test-plugin:runServer -Pmctest26_3
```

The first launch writes eula.txt and stops. Review the Minecraft EULA. If you accept, update that instance's eula.txt yourself and repeat the command. Once Paper reports ready, grant the local test identity permission to use the demo. For the disposable fixture, the server console command is `op ViewelTester`.

```powershell
$env:VIEWEL_MC_ARGS='{"address":"127.0.0.1:25573","timeoutMs":10000}'
node verification/mctest/probe.mjs mc_connect
$env:VIEWEL_MC_ARGS='{"command":"vieweltest preview"}'
node verification/mctest/probe.mjs mc_command
Remove-Item Env:VIEWEL_MC_ARGS
node verification/mctest/probe.mjs mc_snapshot
```

Use the widget ID from the current snapshot with `mc_click_widget`. Use `mc_type` for focused input and `mc_key` for Escape. Original screenshots land under the ignored client run directory. The SDK probe writes scaled previews to the ignored artifacts directory. Use maxSize 768 for normal screens, 512–768 for selected animation frames and 1280 for tooltip or font inspection. The observed client used a 1280×720 window, effective GUI scale 3 (Auto), en_us and no optional resource packs. Set scale 3 explicitly when testing other displays. Repeat in ko_kr for Korean visual verification.

## Verification record

| Level | Observed result |
| --- | --- |
| Compiler | The packaged profile bundle compiled and rendered logical views in English and Korean. Tests checked all six equipment bodies, editor initial value and separate Save/Cancel policies. |
| Paper startup | After the operator accepted the EULA, Paper 26.3 build 273 enabled ViewelTest and accepted the Fabric client on loopback port 25573. Paper 26.4 build 58 separately enabled the plugin and reached ready on loopback port 25565. The interactive run used 26.3. |
| Client and bridge | The Fabric client logged a WebSocket listener on 127.0.0.1:25599. The stdio bridge returned actual widgets, accepted mouse and Tab input and captured a scaled screenshot. |
| Vanilla native Dialog | In a separate local flat world, a notice contained an EditBox initialized to Tester. A widget click and three typed characters produced TesterXYZ. The snapshot and 768px preview showed the edited value. Sending the same notice again restored Tester. Escape changed SimpleDialogScreen to no screen. |
| Viewel client UX | English and Korean connected runs passed on 26.3. Actual screenshots showed a two-column profile, the native sword tooltip and distinct Itemel animation frames. A transient Minecraft chat-security toast obscured part of the title immediately after login. |

The editor investigation found that Cancel previously validated required inputs. Back and Close presets now bypass input reads. Save retains validation. The regression test verifies the compiled button policies.

## Connected regression results

Run `node verification/mctest/scenario.mjs` in en_us and `node verification/mctest/scenario.mjs --korean` in ko_kr. Use the disposable test identity and world: the scripts toggle marked gear and replace the test player's helmet. The Korean run used fixed GUI scale 3.

- The same session UUID survived Profile, Stats, Equipment, Stats and Profile. Frame arguments identified the parent and the shared change count survived Back. Starting a new session changed the UUID and cleared the test nickname.
- With empty armor and main hand, the marked test set changed attack damage from 1 to 7, armor from 0 to 8 and attack speed from 4 to approximately 1.6. Stored values matched live server attributes. The sword tooltip showed 7 damage and 1.6 attack speed.
- Three invalidations in one tick increased the logical render count from 1 to 2 and kept the send count at 1. Explicit refresh of identical content also kept the send count at 1. The presentation comparison now ignores the internal frame-clock sample when content and all other context values match. Eight changed-state refreshes in one tick sent once; another explicit request after the minimum interval sent the last value.
- English and Korean saves updated the profile. Cancel worked with an empty draft. A real helmet change left typed text intact. Escape followed by invalidation kept the screen closed. A subsequent inventory screen remained open through another equipment change.
- A delayed request showed Loading, simulated failure showed Error, and retry reached Ready after explicit refresh. A request completing after navigation and replacement did not reopen or modify the replacement profile.
- The Korean animation run sampled all three frame indices over four ten-tick cycles. Tick 120 showed the third frame and 100% progress. With a Stats child open for 1.8 seconds the parent clock changed from tick 5 to tick 10 across navigation overhead. Pause/resume, stop and restart ran through native buttons. These samples establish explicit-action presentation only. Still images cannot quantify sub-frame flicker or establish smooth continuous playback.
- The first inventory assertion ran before the next client tick. Waiting for the actual inventory screen fixed the automation and the scenario passed on rerun. The profile changed to two columns so all navigation buttons fit at the tested resolution.

Direct replay of an obsolete native callback token and replacement by a separate third-party plugin were not exercised. The 26.3 external-screen test used the vanilla inventory.

## Connected run

1. Open Profile and record the session UUID via `/vieweltest debug`. Navigate to Stats, Equipment, Back and Back. Compare UUID, frame arguments, shared gear-change count and native values with the debug command at each step. Reopening the root command starts a new session.
2. With the main hand and chest empty, toggle the test set. Inspect both item bodies, hover for a tooltip, then return to Stats. Compare displayed values with the live and stored attributes in debug output. Toggle again to remove the marked set.
3. In Editor, type without submitting. Trigger an equipment change from the local server console. Capture the input before and after. Save, reopen and check the initial value. Clear the field and Cancel. Repeat with Escape and with the inventory open; watch whether subsequent invalidation reopens a dialog.
4. Compare invalidation, render and send counters. Make several changes in one tick; use manual Refresh after the five-tick minimum interval. Record both logical evaluation and network presentation. Verify no unsolicited replacement.
5. In Animation, sample after explicit Refresh at different ticks. Compare text index, item material and eased progress. There are three ten-tick frames repeated four times. Pause, resume, restart and stop. Leave the frame, then close the session. Inspect flicker only from real captures or observation.
6. In Async, start a successful request and observe Loading. After 60 ticks use Refresh for Ready. Simulate failure, refresh and retry. Leave immediately after starting a load and open another session; check that the later completion changes neither screen nor new state.

Sources: [MCTest installation](https://mctest.coolerpromc.com/guide/getting-started), [client tool reference](https://mctest.coolerpromc.com/reference/tools), [run-task](https://github.com/jpenilla/run-task), [resource-factory](https://github.com/jpenilla/resource-factory).

## Journal regression on Paper 26.4 build 58

The current fixture exercises the relocated AnvilGUI editor and both locales. Earlier native-editor results above describe the native fixture. Run `node verification/mctest/anvil-scenario.mjs` in English for empty and overlength input, the exact 16-unit boundary, retry, literal Unicode text, cancel, repeated edits, session replacement, disconnect while editing and inventory conservation. The earlier test-plugin bridge pinned snapshot 1.10.13-20261012.033955-1 and includes the upstream license. Its 26_R1 adapter opened on this build. The library exposes an optional editor without an AnvilGUI dependency. [Upstream source](https://github.com/WesJD/AnvilGUI) · [Artifact repository](https://mvn.wesjd.net/)

See the [design comparison](design-comparison/README.md) for fixtures, ten frames, coordinate extraction and the item size probe.

The integrated Paper renderer accepts a revision-scoped title decoration. See [Anvil configuration and lifecycle](anvil.md).

## Folia region verification

The local regression used Folia 26.3 build 30 and two Minecraft 26.3 clients with MCTest 26.3.0.4. Start the server on loopback port 25573, install the built test plugin, and grant both local test users permission to teleport and change game mode. Launch `./gradlew -p verification/mctest runClient` and `./gradlew -p verification/mctest -PsecondRegionClient runClient` separately. The second run uses its own game directory and MCP port 25600. The first uses port 25599. With both clients on the title screen, run `node verification/mctest/folia-regions.mjs` from the repository root.

The two clients opened independent sessions 8,192 blocks apart, changed equipment, returned to the parent, exercised animation and async completion concurrently, and retained their session IDs across teleport and refresh. The original scheduler regression used the Native text field. The follow-up two-region regression uses the real AnvilScreen. A pack reload in one region preserved the other session ID. Three invalidations produced one evaluation and no additional presentation. The second session counters stayed unchanged. The `--timeout` run observed both sessions expire after 6,000 ticks and opened a new session. In a separate `--canvas` run, the client loaded the 69,837-byte ZIP (SHA-1 `11245937c3748fee2562fb645aea204dddf36a15`) and clicked the Stats glyph in the profile. Server shutdown disabled the plugin. Run the scenario with `--anvil-shutdown` to verify disconnect and leave both editors open for a server stop. See [Anvil runtime verification](history/anvil-verification.md#folia-executor-and-container-access).

Paper 26.4 build 58 with MCTest 26.4.0.1 passed the Canvas and Anvil scenarios, including live attributes and inventory conservation. A Folia 26.4 release was unavailable during verification. The other pack targets were verified from official client metadata. The same RPG artifact has not been run on 1.21.x, including the Adventure 4.x hosts.

## Canvas forms and chest profiles on Paper 26.4

The loopback fixture used Paper build 58 (commit `7996df6`), the matching 26.4 Fabric client and MCTest over stdio. The server was started from the checksum-verified build 58 JAR. Selecting the Minecraft version in run-paper alone does not pin a Paper build. The journal ZIP was 104,583 bytes, SHA-1 `d623bca1661d15bce8652b0fab1e899e1a80598e`. Its 236 entries include both header textures and the original journal resources.

- `canvas-scenario.mjs` types into the real field, invalidates and refreshes during editing, saves through the native button and exercises Cancel and Escape. It retires a session while its dialog is visible and presses the old Save button to test a stale submission. See the [English editor](screenshots/canvas-form-en.jpg) and [Korean editor](screenshots/canvas-form-ko.jpg).
- `container-scenario.mjs` checks the same menu ID and unchanged neighboring slots across animation frames, compares equipment before and after the action, and checks the player inventory. It exercises shift-click, hotbar/offhand swap, double-click, drop, normal pickup and an occupied-cursor drag. It opens a separate Bukkit inventory and confirms invalidation leaves it displayed after the Viewel session ends.
- `anvil-scenario.mjs` uses slot 31 on the chest profile. It verifies valid and invalid edits, the length boundary, Unicode text, cancel, unchanged XP, session identity, replacement, disconnect and inventory conservation.
- On a fresh connection the native preview presented an ordinary multi-action dialog. Declining the container pack prompt opened the ordinary chest with its plain title. Clicking Close retired its session.

The tests observe the client menu ID, item stacks, UI and server-side state. They do not count network packets or measure frame timing. This feature run targets Paper 26.4. Earlier Folia and older-version results above describe their respective baselines.

## Dynamic raster verification

On an authenticated test player, open `/vieweltest profile` and allow the journal
pack. For a loopback offline MCTest instance, the test plugin optionally reads
`plugins/ViewelTest/test-skins/<player UUID>.png` when `offline-portrait-fixture`
is enabled and the player has no skin URL. Use a locally owned standard 64×32 or
64×64 skin. The same bounded decoder, hat blending, asynchronous cache and
Profile renderer handle this fixture. Leave the option disabled for the vanilla
fallback check. Keep the source skin outside the repository.

Open `/vieweltest raster`, capture the client framebuffer, click **Move player**,
and capture again. At GUI scale 3 the four marker centers move by 9, 18, 9 and 9
physical pixels. The pack revision stays constant. The [raster cost comparison](raster-verification/README.md)
measures the complete tree, glyphs, signed spaces, Adventure JSON bytes and separate
render and serialization times. Run `pwsh -NoProfile -File verification/mctest/raster-costs.ps1`
from the repository root after building the library and preparing the local Paper libraries.

Run `python3 verification/mctest/raster-scenario.py path/to/fixture.png` with the
loopback client connected and the pack applied. The profile check uses English
and the default 48-pixel portrait. The map check clicks the declared Canvas action, checks the marker label, and samples every cell in all four
tiles at their declared framebuffer origins, including the transparent corners.
Omit the skin argument to run only the map checks.

The [named animation playback run](animation-verification/README.md) records the Paper 26.4 build 58 Canvas controls, preserved input, idle presentation counters and framebuffer samples.

## Integrated 26.4 verification

The integration fixture used a checksum-verified Paper 26.4 build 58 server and Minecraft 26.4 with MCTest Fabric 26.4.0.1 and stdio bridge 0.4.0. The game server, pack host and bridge all listened on loopback. The compiled journal pack was 104,455 bytes with SHA-1 `3eb89eb51876fa7102e8108c7008459fde381144`. It contained 234 ZIP entries, five fonts, 177 bitmap providers and 469 bitmap glyph slots.

| Client check | Observed result |
| --- | --- |
| `canvas-scenario.mjs` | English and Korean profiles opened after pack confirmation at GUI scales 3 and 2 respectively. Native Save, Cancel and Escape worked within the Canvas flow. Refresh preserved the draft. An ended session rejected a displayed Save callback. Idle playback preserved the dialog revision, and a repeated Stop click received one dialog response. |
| `scenario.mjs --korean` | Native navigation, input and close passed at GUI scale 2. One burst sent one presentation. The sampled frame clock resumed at 25 ticks after leaving at 15 ticks, and an eight-frame loop wrapped from tick 150 to tick zero. |
| `container-scenario.mjs` | Item frames and the typed tween midpoint and endpoint reused the same menu. A rejected candidate preserved the old slots and action mapping. A click still dispatched after a title-changing refresh request. A foreign inventory remained visible after the chest session ended. |
| `anvil-scenario.mjs` | Opening the editor from the chest preserved session identity. Refresh preserved unsubmitted text. Validation retry, the 16-character limit, literal Unicode, Escape, replacement and disconnect preserved inventory and experience. |
| `raster-scenario.py` | The local fixture skin matched all 64 face and hat pixels. Four map tiles matched their expected positions, dimensions, colors and transparent cells before and after the marker action. The marker advanced with the loaded pack revision unchanged. |
| `pack-failure.mjs` and `pack-reload.mjs` | A real download failure fell back to a native dialog and recovered in the same session. An invalid glyph candidate kept the old pack usable. A successful glyph remap fell back for a pinned Canvas and removed the decoration from a pinned chest. A later refresh kept that plain menu. |

In the native refresh comparison on the same server and client versions, three invalidations produced one logical evaluation and no automatic presentation on both revisions. An explicit refresh after that raised the send count from one to two on the prior master (`a0fd103`). The English integration run kept it at one. An eight-call refresh burst added one presentation on each revision.

The offline portrait fixture exercised the renderer after local file acquisition. Authenticated skin downloads and packet-level animation timing were outside this run.

### Canvas transition trace on Paper 26.4

The Paper 26.4 transition check uses the isolated `-Pcanvas26_4` Loom client and
`node verification/mctest/canvas-scenario.mjs --trace`. The verification-only mixin
records each `Gui.setScreen` entry and return, screen identity, scaled mouse position
and mouse grab state in `run-26.4/logs/latest.log`. The script checks transitions
between Canvas routes and records replacements separately from assigning the same screen.

On Paper 26.4 build 61 and Minecraft 26.4 at 1280×720, Profile to Stats, Equipment
and Back, list page changes, and explicit animation refresh each replaced the screen
once. No intermediate world screen or mouse grab appeared during those Canvas transitions.
A second Stop on the stopped animation replaced zero screens. The warning button remained;
the input-free scene had no native confirmation button. The form retained its text,
Save and Cancel controls. Escape followed by invalidation left the screen closed.

The MCTest click position is synthetic. For example, Profile to Stats started at
logical (159, 212) and ended at (-58, 176) when the client synchronized with the window
pointer. Screen tracing detects a return to gameplay but cannot measure GPU frame pacing
or guarantee the absence of a visible flash on every client.

### Folia 26.3 integration

Folia 26.3 build 30 (`4e39ccd`) ran the plugin compiled with `-Pmctest26_3`. Two Minecraft 26.3 clients used MCTest Fabric 26.3.0.4 and the 0.4.0 bridge. The server used one region scheduler worker. The clients occupied separate regions and the scenario checked that invalidating one Stats frame left the other session's counters unchanged. Both clients navigated, used independent equipment actions and opened plain chests after declining the pack. Anvil submissions and Escape stayed within each owning session. A teleport that closed the chest retired that session. Reopening allocated a new ID, and the unmoved player's session survived the teleport and the other player's registry reload. A fresh connection accepted the 26.3 pack and opened Stats by clicking the Canvas glyph.

The 26.4 Folia version was absent from the PaperMC download API during verification. These results describe the 26.3 runtime.

## Font metrics

After the 26.4 Canvas scenario, run `py -3 verification/mctest/font-widths.py`.
It opens a separate dialog for each font and measures the distance between two
colored markers in the original PNG. At GUI scale 2 the default sample measured
48 logical pixels and the bold caption sample measured 53, matching predictions.
Both include italic text, Korean, Japanese, Chinese, a supplementary code point
and a negative journal-font space. These measurements cover advances, not italic
ink overhang or native TTF rasterization.

## Dialog warning button

[The warning policy](resource-pack.md#dialog-warning-button) was tested with matching local Paper and Fabric clients at 1280×720. The idle warning disappeared with `HIDE` in a vanilla notice and in the 26.4 Viewel Canvas profile. The pack has global scope. Without prior knowledge of the button's location, a mouse user has no visible indication of the warning or the disconnect route until hovering over the blank space. Keep `SHOW` for discoverability.

| Client and Paper build | MCTest | Locale and GUI scale | SHOW idle | HIDE idle | HIDE hover | HIDE keyboard focus |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| 26.4 build 61 | 26.4.0.1 | English, 2 | 280 | 0 | 280 | 280 |
| 26.3 build 273 | 26.3.0.4 | Korean, 3 | 630 | 0 | 630 | 630 |

Counts are yellow pixels (R > 200, G > 160, B < 130) in the 20×20 GUI button rectangle on the original framebuffer. The widget stayed visible to the client UI, active and at the same coordinates in both modes. The 26.4 notice used (362, 7), the 26.3 notice (255, 7) and the 26.4 Canvas (315, 7). These are measurements for the specified titles and scales. Other titles can move the button.

1. Use the loopback fixtures above. Set `hide-canvas-focus-border: false` and `dialog-warning: SHOW`. Request `/vieweltest pack` and verify the matching `SUCCESSFULLY_LOADED` hash. Repeat with `HIDE` using `/vieweltest pack-reload`.
2. Run `/dialog show @s {type:"minecraft:notice",title:"Dialog accessibility",can_close_with_escape:false,body:{type:"minecraft:plain_message",contents:"Warning button verification",width:200}}`. Move the cursor away, capture the screen and inspect the ImageButton with `mc_snapshot`. Escape left the notice open.
3. Hover over the button. The vanilla icon and localized tooltip appeared in both modes. Click to open the warning, then choose Back. With `HIDE`, move the pointer away and Tab through the text and OK to the warning. The third Tab revealed the icon and tooltip. Enter opened the warning. Pressing Enter on the focused Disconnect button ended the connection on both servers. Both logs recorded the player leaving.
4. Restore the original local config after testing. No other resource packs were enabled. This test did not cover earlier clients, screen readers or competing overrides.

The only ZIP difference within each pair was the added idle PNG. Both SHOW archives had 241 entries, no Minecraft namespace assets and no shaders. HIDE added one entry. The 26.3 fixture logged a pre-existing newer configuration version (32 vs 31) during startup and completed the test.

| Client | Policy | ZIP bytes | SHA-1 |
| --- | --- | ---: | --- |
| 26.4 | SHOW | 107526 | `79d4a18b0b19d0eb33e9a2b6d660d3edc696aead` |
| 26.4 | HIDE | 107817 | `144575d60e9e809141f45dfa6449410cda278f34` |
| 26.3 | SHOW | 107525 | `8e190a12e68f0dc5eba9ad62698d565f6f1a483f` |
| 26.3 | HIDE | 107816 | `b4eac10c1f7c5b09238fd10893e74bb3a2518f2c` |

## Optional focus shader comparison

Start the loopback 26.4 server and 26.4 MCTest client, connect the client and accept
the journal pack. Run `py -3 verification/mctest/focus-border.py` with Pillow and
the existing MCTest Node dependencies installed. The script temporarily changes the
local plugin config, reloads the pack, checks the matching load acknowledgement,
and restores the original config and pack. PNGs are in `verification/mctest/artifacts/focus-border/`.

At 1280×720 and GUI scale 2, the unfocused Canvas top edge contained 0 pure white
samples. After a click it contained 480 of 480 with the default pack and 0 of 480
with the overlay. The native text body's focused edge changed from 200 of 200 to
0 of 200. Both packs rendered the inventory slots and chat input. A 280×100 physical
pixel crop of the ordinary inventory grid matched byte for byte. This comparison
covers that grid and those screens; other GUI decorations can still lose white pixels.

## Equipment enhancement and alignment

### Automatic forge updates

Paper 26.4 build 64 and Minecraft 26.4 with MCTest Fabric 26.4.0.1 passed the English and Korean Canvas scenario at 1280×720, GUI scale 2. After one attempt, snapshots showed increasing progress and a 100% success result without another click. A second attempt rejected a duplicate click and showed failure with four materials left. The scenario also checked the editor draft, Back, Stats, retry and stale input after closure. Both interrupted attempts logged one fallback each. Completed attempts produced no fallback.

The separate `/vieweltest preview` runs without an applied pack showed Native progress at 7%, 50% and failure at 100% in English, and 2%, 38% and success at 100% in Korean. Replacing an active Korean attempt left Profile visible past the deadline and logged one `REPLACE`. Quitting during another logged one `QUIT`. The applied Canvas pack was 108,300 bytes with SHA-1 `6a35c58c49d0bfcf4769203dd51ba68d0ed248b1`.

Run `node verification/mctest/canvas-scenario.mjs` with the loopback fixture above, adding `--korean` for Korean. The inventory and Anvil scenarios also passed. These checks do not establish smooth playback, a reliable Dialog close signal or Folia runtime behavior. Death, timeout, send failure, shutdown and scheduler retirement were exercised with mocked platform boundaries in `SessionTerminationTest`.

### Earlier manual sampling

The loopback fixture ran Paper 26.4 build 61, Minecraft 26.4, MCTest Fabric 26.4.0.1 and bridge 0.4.0 at 1280×720, GUI scale 2. These are actual client screenshots of the 352×224 journal.

| State | English | Korean | Server observation |
| --- | --- | --- | --- |
| Ready | [EN](screenshots/enhancement/enhance-ready-en.jpg) | [KO](screenshots/enhancement/enhance-ready-ko.jpg) | Level 3 and eight materials |
| Forging | [EN](screenshots/enhancement/enhance-forging-en.jpg) | [KO](screenshots/enhancement/enhance-forging-ko.jpg) | Two clicks left six materials and one committed upgrade |
| Success | [EN](screenshots/enhancement/enhance-success-en.jpg) | [KO](screenshots/enhancement/enhance-success-ko.jpg) | Level 4 and 14 demo attack points |
| Failure | [EN](screenshots/enhancement/enhance-failure-en.jpg) | [KO](screenshots/enhancement/enhance-failure-ko.jpg) | Level 4 and four materials |
| Stats | [EN](screenshots/enhancement/enhance-stats-en.jpg) | [KO](screenshots/enhancement/enhance-stats-ko.jpg) | Shared demo result shown separately from player attributes |
| Equipment | [EN](screenshots/enhancement/equipment-slots-en.jpg) | [KO](screenshots/enhancement/equipment-slots-ko.jpg) | Two equipped items and four empty slots |

The earlier scenario checked server state, manually sampled progress, retry, Back during playback and submission after session retirement. The final retry reached level 5 with two materials. Remaining idle did not resend the Canvas. The English run also measured 48 GUI pixels for the mixed default-font line and 53 for the bold caption line, matching both advance tables. The raster probe preserved all four map origins. Container and Anvil checks covered deferred clicks, slot protection, draft input, replacement and disconnect. Transition traces showed a direct dialog replacement without mouse grab. MCTest injects coordinates, so this does not establish physical cursor position on all clients.

The delivered ZIP with the optional focus overlay is 108,009 bytes, SHA-1 `e3f315fcfe74382a8fff4a69fe46bb04323c164e`. Its 242 entries include five fonts with 184 bitmap providers, 493 non-padding bitmap characters (194 journal, 243 caption and 56 raster), 80 signed spacing entries across four fonts and 51 animated GUI tiles. Counts exclude the referenced vanilla font.

For Korean caption changes use Noto Sans KR and the Sharp installation used by `build-rename-skin.mjs`. Run `node verification/mctest/build-caption.mjs`, then run `generate-font-metrics.py` with the 26.4 client JAR, assets directory, asset index, output `journal/caption.metrics` and the source `journal` directory. Include dynamic button text in the caption script. Missing glyphs fall back to the default baseline.
