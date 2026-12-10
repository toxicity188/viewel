# Client testing with MCTest

The primary build uses Paper 26.4. The MCTest installation guide listed 26.3 as its newest client artifact on December 10, 2026. The isolated fixture uses Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, MCTest Fabric 26.3.0.4 and the Node stdio bridge mctest-mcp 0.4.0. The matching Paper test run selected build 273. Use JDK 25 and Node 22 or newer.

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
$env:VIEWEL_MC_ARGS='{"command":"vieweltest"}'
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

Direct replay of an obsolete native callback token and replacement by a separate third-party plugin were not exercised. The external-screen test used the vanilla inventory. No client UX claim is made for 26.4.

## Connected run

1. Open Profile and record the session UUID via `/vieweltest debug`. Navigate to Stats, Equipment, Back and Back. Compare UUID, frame arguments, shared gear-change count and native values with the debug command at each step. Reopening the root command starts a new session.
2. With the main hand and chest empty, toggle the test set. Inspect both item bodies, hover for a tooltip, then return to Stats. Compare displayed values with the live and stored attributes in debug output. Toggle again to remove the marked set.
3. In Editor, type without submitting. Trigger an equipment change from the local server console. Capture the input before and after. Save, reopen and check the initial value. Clear the field and Cancel. Repeat with Escape and with the inventory open; watch whether subsequent invalidation reopens a dialog.
4. Compare invalidation, render and send counters. Make several changes in one tick; use manual Refresh after the five-tick minimum interval. Record both logical evaluation and network presentation. Verify no unsolicited replacement.
5. In Animation, sample after explicit Refresh at different ticks. Compare text index, item material and eased progress. There are three ten-tick frames repeated four times. Pause, resume, restart and stop. Leave the frame, then close the session. Inspect flicker only from real captures or observation.
6. In Async, start a successful request and observe Loading. After 60 ticks use Refresh for Ready. Simulate failure, refresh and retry. Leave immediately after starting a load and open another session; check that the later completion changes neither screen nor new state.

Sources: [MCTest installation](https://mctest.coolerpromc.com/guide/getting-started), [client tool reference](https://mctest.coolerpromc.com/reference/tools), [run-task](https://github.com/jpenilla/run-task), [resource-factory](https://github.com/jpenilla/resource-factory).
