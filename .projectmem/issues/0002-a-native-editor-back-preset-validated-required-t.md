# #0002 A native editor back preset validated required text and prevented cancellation after clearing the draft.

- 2026-12-10T12:47:12Z `issue`: A native editor back preset validated required text and prevented cancellation after clearing the draft. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- 2026-12-10T12:47:16Z `attempt`: Mark back and close presets as skipping form reads; the packaged editor regression asserts distinct Save and Cancel behavior. (worked)
- 2026-12-10T12:47:20Z `fix`: ProfileBundleTest passes for both locales and confirms that Cancel skips input validation while Save reads inputs. Native interaction still awaits server EULA.
