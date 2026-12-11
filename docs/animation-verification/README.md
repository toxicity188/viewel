# Animation client verification

Tested the RPG showcase from commit `734ca0310a65826113419026e272a875d918fe8d` on loopback Paper 26.4 build 58 (`7996df6`). The client ran Minecraft 26.4, Fabric Loader 0.20.1 and MCTest 26.4.0.1 with the English locale. Screenshots below come from the client framebuffer.

| Interaction | Observation |
| --- | --- |
| Open Animation from the profile and leave it idle | Across four captured samples the dialog stayed at 14 sends and revision 27. The atlas item and progress strip visibly changed between samples. |
| Pause, wait over one second, then click Refresh | The sampled progress held at 1%. The complete rendered widget text matched before and after Refresh. Resume returned the status to Running. |
| Seek the fixture to tick 100 | The dialog displayed frame 3 of 8 and 69%. Restart showed frame 1 and 0%. After waiting and clicking Refresh the client showed frame 5 and 19%. |
| Stop | The dialog displayed Stopped, frame 8 of 8 and 100%. |
| Type in the editor, invalidate, then submit | The textbox retained `CanvasTester` after invalidation. The profile displayed the submitted value. |
| Escape from the running animation, then invalidate | The client kept the screen closed. The seven-route Canvas scenario also completed its subsequent inventory ownership and navigation checks. |

The four idle samples were taken approximately one second apart. In the first pair of 768 × 432 screenshots, 1,261 pixels changed in the item area (x 218–292, y 172–248) and 593 in the bar (x 390–714, y 227–240), counting pixels whose largest absolute RGB channel difference exceeded 25. This measures a client atlas effect while the displayed server revision stays stable. It does not measure frame rate.

[Idle sample 1](animation-idle-0-en.jpg) · [Idle sample 2](animation-idle-1-en.jpg) · [Seek](animation-seek-en.jpg) · [Stop](animation-stopped-en.jpg)

The run used the packaged test plugin and the MCTest stdio bridge. The Canvas scenario used a 15-tick response window for commands so its initial diagnostics read completed on the software-rendered client. The fixture check used `/vieweltest fixture`, opened Animation and then issued `/vieweltest sample-frame`. The compile-time Paper API remains 26.4.build.56-alpha.

## Active playback during text entry

A separate run used the same PR #3 classes and changed only the local test JAR's YAML. The existing Anvil rename view received one looping numeric body track (frames 0 and 1, ten ticks per frame). After typing `AnimationDraft`, the server's logical render count advanced from 6 to 13. Sends remained at 2 and revision remained at 3. The MCTest textbox still contained the exact draft. Clicking the output slot submitted it, and the profile displayed the new name.

## Disposable Container integration check

The base of PR #3 has no Container renderer. A detached, disposable integration tree combined the tested animation commit with PR #1 at `f5552fc317c8684bfda77da349b89a9197d47f60`. The test build combined the owner, busy and editing checks with animation-driven evaluation in `updateDirty`, preserved dirty handling in `refresh`, and honored both animation and owned-renderer refresh in `dispatch`. It replaced the Container's legacy frame-item body with the showcase's declarative Itemel track at the same body index.

On the same loopback client, the Container scenario observed menu ID 1 across two distinct frame samples. Slot 16 changed from emerald to gold ingot. Every other reported slot matched. Protected clicks, equipment navigation, returning to the same session, foreign-inventory replacement, Escape and the deferred-click regression passed. This checks client-visible slots and menu identity; packet counts were not measured. The integration adjustments were local to that test build.

## Typed playback and tween regression

The updated plugin passed the seven-route English Canvas scenario on loopback Paper 26.4 build 58 and Minecraft 26.4. A paused sample survived explicit refresh, Resume and Restart remained clickable, and Stop reached 100%. An extra Stop click dismissed the Minecraft dialog client-side. One dialog response retained the stopped display and the subsequent Back click succeeded. Idle playback left sends and revision unchanged. The editor kept its draft across invalidation and the profile displayed the submitted name. These checks used the ordinary Showcase and did not replace the earlier fixture captures.

With PR #1 at `f5552fc317c8684bfda77da349b89a9197d47f60` integrated only in a disposable tree, the Container scenario passed again on the same test instance. Its two inventory snapshots had the same menu ID, different items in slot 16, and equal entries at every other reported slot. Equipment navigation, slot protection, foreign inventory ownership, Escape and the deferred click also passed. Packet counts were not measured. The custom Java value, easing, reactive tween and scope contracts were checked with deterministic clocks in the automated suite.
