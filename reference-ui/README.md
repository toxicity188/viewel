# Viewel RPG Character Journal — design references

These are original vector design mockups for an AI implementation agent, **not Minecraft screenshots or ready-to-use resource-pack textures**. The attached `profile.yml` is the original behavior contract; it is preserved unchanged in the bundle. Each view uses a 352 × 224 logical GUI-pixel artboard, exported as a 1056 × 672 PNG. `overview.png` combines all ten variants. Exact positioning and visual effects must be checked against the actual Minecraft client, not assumed from the mockups.

| File | Route | Design intent |
|---|---|---|
| 01-profile | profile | Portrait, name, health, experience, six navigation buttons, Close |
| 01-profile-ko | profile | Korean localization and fit example |
| 02-stats | stats | Five actual attributes, equipment-change count, progress |
| 03-equipment | equipment | Six gear slots with tooltips; toggle, refresh, back |
| 04-rename | rename | Native text input handoff, Save and Cancel; position illustrative |
| 05-animation | animation | Frame icon/text, timeline and controls |
| 06-async-loading | async | Loading state |
| 06-async-ready | async | Ready state |
| 06-async-error | async | Error/retry state |
| 07-list | list | Five entries; pagination and disabled previous example |

The `layout-manifest.json` records target button rectangles and the exact corresponding source YAML button definitions, plus the original body/input definitions. Source indices are zero-based. Rectangles are suggested logical layout targets, not measured click hitboxes. Equipment slot icons are illustrative original silhouettes, not extracted Mojang textures. Values and names are examples, never hardcoded live data. In particular, a displayed progress percentage is not a promise that the corresponding provider already exposes a numeric value. Inspect its actual implementation and extend only as needed.

Visual system: dark journal background (#1b181c), dark panel (#272228), brass border (#89643c), gold accent (#d7b477), cream text (#f0e0bd), muted text (#b8a98e), health red (#b95051), progress green (#76a776), blue (#719fbb). Reuse tiled or nine-slice frames, button states, slot backgrounds, icons, and progress tracks/fills. Fonts in SVG are preview font references, not bundled font files or requirements for a Minecraft pack. Use actual supported Minecraft/custom font metrics and check Korean coverage. Do not flatten the entire view into a static texture. Keep text, items, progress, input and buttons dynamic. Retain Native Dialog fallback for every route; `rename` intentionally uses native input rather than pretending arbitrary Canvas keyboard capture is available.
