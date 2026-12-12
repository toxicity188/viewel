# #0029 Assess whether a pack-only option can hide the global Dialog warning sprite while preserving discoverability, access to the warning screen and server exit.

- 2026-12-12T04:05:54Z `issue`: Assess whether a pack-only option can hide the global Dialog warning sprite while preserving discoverability, access to the warning screen and server exit. [resource-pack]
- 2026-12-12T04:12:33Z `attempt`: 26.4 build 61 with the optional focus shader off. Only the idle PNG differs between SHOW and HIDE. Hover and Tab restored the warning and tooltip, click and Enter opened WarningScreen, Back returned and Disconnect ended the connection. (worked)
- 2026-12-12T04:15:10Z `attempt`: 26.3 build 273 Korean scale 3 passed Show/Hide, hover, tooltip, click, Back, Tab, Enter and server-confirmed Disconnect. The idle icon dropped from 630 yellow pixels to 0. Both hover and keyboard focus restored 630. (worked)
- 2026-12-12T04:16:36Z `fix`: Added ResourcePack.withDialogWarning and demo dialog-warning (SHOW by default). HIDE adds only the idle PNG. 53 project tests, both consumer modes and real 26.3/26.4 warning and disconnect checks passed. Documented global discoverability loss.
