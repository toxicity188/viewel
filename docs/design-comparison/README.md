# RPG Character Journal design regression

The reference column contains the original SVG rasterized at 1056×672. The adjacent column contains a crop of a real Minecraft framebuffer. Full-frame JPEGs retain the native dialog title, footer and world. The cropped scene measures 352×224 logical pixels. No screen-sized screenshot is used as a game asset.

[Original implementation, screens 1–5](before/overview-1.jpg) · [Current screens 1–5](overview-1.jpg) · [Original implementation, screens 6–10](before/overview-2.jpg) · [Current screens 6–10](overview-2.jpg)

## Caption alignment and native editor

[Anvil reference and actual client, side by side](alignment/rename-reference-client.png) · [Editable SVG](../../reference-ui/04-rename.svg) · [Rendered reference](../../reference-ui/04-rename.png) · [Korean client](anvil-26.4-ko.jpg)

The original 352×224 Profile Editor SVG and PNG guide this 176×166 native inventory skin. The full panel, layered border, pencil and fields follow the original palette. The editable name, item stacks and actions use native widget and slot positions. The comparison preserves each aspect ratio.

In each close-up, the upper strip is the previous framebuffer and the lower strip is the current framebuffer, enlarged with nearest-neighbor sampling. Margins below count logical pixels above and below the light caption ink within the same box.

| Sample | Previous top / bottom | Current top / bottom |
| --- | ---: | ---: |
| [01-profile-ko](alignment/01-profile-ko-zoom.png) | 10 / 1 | 6 / 5 |
| [01-profile](alignment/01-profile-zoom.png) | 9 / 2 | 5 / 6 |
| [02-stats](alignment/02-stats-zoom.png) | 9 / 1 | 5 / 5 |
| [03-equipment](alignment/03-equipment-zoom.png) | 9 / 1 | 5 / 5 |
| [05-animation](alignment/05-animation-zoom.png) | 9 / 2 | 5 / 6 |
| [06-async-error](alignment/06-async-error-zoom.png) | 9 / 1 | 5 / 5 |
| [06-async-loading](alignment/06-async-loading-zoom.png) | 9 / 1 | 5 / 5 |
| [06-async-ready](alignment/06-async-ready-zoom.png) | 9 / 1 | 5 / 5 |
| [07-list](alignment/07-list-zoom.png) | 9 / 2 | 5 / 6 |
| [02-stats-row](alignment/02-stats-row-zoom.png) | 0 / 10 | 5 / 5 |
| [05-animation-row](alignment/05-animation-row-zoom.png) | 0 / 11 | 5 / 6 |

The buttons still use their existing two clickable rows. A font with adjusted ascent positions the label on the first row. Korean glyphs keep a nine-pixel advance; the initial variable-width atlas shifted the painted border and missed the left-edge click. The final atlas passed the same Korean edge test. Stats captions and timeline numbers use the same baseline. The list entry rows were already centered; only their footer needed the adjustment. Run `node verification/mctest/compare-alignment.mjs` after the ordinary capture and design comparison. It checks a maximum one-pixel margin difference for the eleven close-ups and separately checks all 41 measured button captions. [All button margins](alignment/button-caption-margins.json). [Measurement data](alignment/measurements.json)

## Measurements

Each row gives the old and current values. Button intersection-over-union measures painted border overlap against the corresponding SVG action. RGB error is the mean absolute difference per color channel on the 352×224 scene, from 0 to 255. The historical sample comes from a JPEG contact sheet. Absolute differences include Minecraft typography, dynamic samples, resampling and JPEG loss. Use these values to compare composition, not as a percentage of fidelity.

| Scene | Mean button IoU, old / current | RGB error, old / current | Observation |
| --- | ---: | ---: | --- |
| [01-profile-ko](01-profile-ko-pair.jpg) · [frame](01-profile-ko-client.jpg) | 47.0% / 71.0% | 26.68 / 20.05 | Korean labels, independent health and XP bars, lower-right Close. |
| [01-profile](01-profile-pair.jpg) · [frame](01-profile-client.jpg) | 47.0% / 71.0% | 26.71 / 20.53 | Level 28, enlarged default face and independent health and XP. |
| [02-stats](02-stats-pair.jpg) · [frame](02-stats-client.jpg) | 32.7% / 77.8% | 21.52 / 16.51 | Five tinted rows with right-aligned values. Live equipment and capture fixtures run separately. |
| [03-equipment](03-equipment-pair.jpg) · [frame](03-equipment-client.jpg) | 22.6% / 77.8% | 22.62 / 17.86 | Six cards with item wells, slot names and equipment status. Sprites represent the held objects; the real stack supplies its tooltip. |
| [05-animation](05-animation-pair.jpg) · [frame](05-animation-client.jpg) | 6.2% / 85.0% | 26.52 / 14.9 | Eight segments, a highlighted frame and a three-column control group. The running sample uses the diamond at frame 3/8 and 69%. The reference rounds its sample to 68%. |
| [06-async-error](06-async-error-pair.jpg) · [frame](06-async-error-client.jpg) | 62.4% / 74.9% | 20.14 / 13.28 | Red error card, retry and a fixed footer. |
| [06-async-loading](06-async-loading-pair.jpg) · [frame](06-async-loading-client.jpg) | 52.1% / 74.9% | 19.76 / 14.34 | Pending status uses an empty track with no fabricated percentage. |
| [06-async-ready](06-async-ready-pair.jpg) · [frame](06-async-ready-client.jpg) | 52.1% / 74.9% | 20.5 / 17.82 | Successful load has a green heading and filled track. |
| [07-list](07-list-pair.jpg) · [frame](07-list-client.jpg) | 32.7% / 77.8% | 14.01 / 12.08 | Named entries, five rows per page, page counter and disabled boundary action. |
| [Rename](04-rename-pair.jpg) · [frame](04-rename-client.jpg) | — | — | Native anvil with an editable field and output slot. Its inventory geometry differs from the SVG form. |

Across 41 measured buttons, mean IoU increased from 39.6% to 75.7%. The 1280×720 client placed every Canvas scene at (144, 67). The bright-pixel portrait bounds in both languages measured 52×52. Health filled 214 of 214 track pixels. Experience filled 146 of 214 (68.2%). Error, Loading and Ready now share identical footer rectangles. Previously Error moved both rows by nine logical pixels. A final Equipment pass caught a wide empty-slot sprite overlapping its caption. The renderer now retries at a width-constrained height. The gold border measures x=140–155 inside the off-hand well at x=129–167. The framebuffer regression checks those bounds. [Button coordinates](button-measurements.json) · [Previous coordinates](before/button-measurements.json) · [Scene, portrait and color measurements](visual-measurements.json)

## What changed

The profile now declares nested cards, header hierarchy, colors, button skins, stats, pagination, progress and text alignment. Static text and Itemel display definitions stay in the profile. Live state supplies attribute values, player identity and equipped stacks. Compiled Canvas captions preserve Adventure styles through Lexel. Anvil input keeps user text literal. The capture fixture overlays the SVG sample identity and statistics in a separate session. Equipment still comes from the disposable player's real inventory.

Vanilla bitmap texture cells must fit 256×256. The frame uses two independently positioned 176×224 cells. Native item bodies accepted 16×16 and 64×64 widgets on 26.4. Canvas uses precompiled icons with real stack tooltips; native body widgets have their own layout. The large default face references vanilla skin textures. Downloaded custom skins use the native player-head component and can appear smaller. [Actual item-size probe](native-item-sizes.jpg)

The native anvil uses the vanilla inventory layout. Submit by clicking the output and cancel with Escape. Minecraft text metrics, the concrete player skin and the outer dialog chrome still differ from SVG. Automatic frame-by-frame re-presentation remains disabled. Separate images sample the animation and async state through explicit actions. This comparison does not measure flicker latency or every text baseline.

## Reproduction

1. Launch the isolated Paper 26.4 build 58 server and Minecraft 26.4 client with MCTest Fabric 26.4.0.1 and bridge 0.4.0. Use 1280×720, GUI scale 2. Start with empty main hand and chest slots. [Fixture setup](../client-testing.md#canvas-on-264)
2. Set the client locale to English and run `node verification/mctest/compare-screens.mjs`. Relaunch in Korean and run the same script with `--korean`. The script verifies the active screen, navigates by coordinates, snapshots each state and restores the demo equipment. It stores original PNGs in the ignored MCTest artifact directory.
3. Install Sharp under `verification/mctest/artifacts/comparison-tools` using `npm install --prefix verification/mctest/artifacts/comparison-tools sharp@0.35.6`. Run `node verification/mctest/compare-design.mjs` to rasterize all ten SVGs and rebuild the pairs and measurements.
4. For an additional size check, set GUI scale 3, relaunch in Korean and run `node verification/mctest/compare-screens.mjs --korean --wide`. At 1440×900 the observed logical viewport was 480×300 and the journal began at (74, 37). [Representative frame](profile-wide-ko-client.jpg)

The earlier Canvas-only comparison used a 46,613-byte ZIP. The current journal ZIP is 69,850 bytes with SHA-1 `6d98d03abff1d3e4b6a3dcaf8979f04ec7049936`. The first redesign capture exposed a small default portrait and repeated button corners; the second pass changed the face reference and preserved five-pixel corners in the fitted skins.

The journal paints a 176 by 166 background at the vanilla container origin. The first opaque version obscured the text while leaving both real paper items visible. A 106 by 13 transparent aperture at (61, 21) preserves the native editor. The original design supplies the palette, grain, borders and pencil. Native slot positions determine interaction geometry. [Runtime skin](../../test-plugin/src/main/resources/journal/rename_border.png) | [Korean editing capture](alignment/rename-draft-ko.jpg) | [Framebuffer ink check](alignment/rename-native-ink.json). Rebuild the runtime skin with `node verification/mctest/build-rename-skin.mjs`.

## Portrait and idle playback on Minecraft 26.4

A fresh client connected to Paper 26.4 build 58. The isolated login fixture assigned a real custom skin to the offline test account. The profile rendered its face and hat in the configured 48-logical-pixel portrait. The same pack serves every player. [Custom portrait capture](playback/profile-en.jpg)

The client opened Animation Showcase once and received no click, refresh or key input during the four captures. The session's presentation count and revision stayed constant. The 768-pixel screenshots below are one second apart. Pixel counts use a maximum RGB-channel difference above 24 to exclude JPEG noise.

| Capture interval | Changed icon pixels | Changed bar pixels |
| --- | ---: | ---: |
| [0 s](playback/animation-idle-0-en.jpg) to [1 s](playback/animation-idle-1-en.jpg) | 1,981 | 1,654 |
| 1 s to [2 s](playback/animation-idle-2-en.jpg) | 1,942 | 558 |
| 2 s to [3 s](playback/animation-idle-3-en.jpg) | 1,272 | 572 |
| [Paused](playback/animation-paused-0-en.jpg), [1.1 s later](playback/animation-paused-1-en.jpg) | 0 | 0 |

See the [crop rectangles and results](playback/pixels.json). The regions are inside the journal, so background motion does not affect these measurements.
