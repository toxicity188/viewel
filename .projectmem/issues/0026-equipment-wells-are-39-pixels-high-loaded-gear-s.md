# #0026 Equipment wells are 39 pixels high. Loaded gear sits low and empty_28 scales to 56 pixels wide, forcing an undersized fallback. Inspect book and stat icon offsets too.

- 2026-12-12T00:49:40Z `issue`: Equipment wells are 39 pixels high. Loaded gear sits low and empty_28 scales to 56 pixels wide, forcing an undersized fallback. Inspect book and stat icon offsets too. [test-plugin/src/main/resources/journal/assets.yml]
- 2026-12-12T00:50:48Z `attempt`: Use measured 14-high empty glyphs and 28-high gear with distinct ascents, separate async tile ascents and vertically centered 16-pixel stat variants. (partial)
- 2026-12-12T00:52:26Z `fix`: MCTest pack e3f315fc confirms aligned Korean equipped and empty cells, centered book, timer and gem, and stats row icons. Captured equipment-slots-ko and async idle/loading/error.
