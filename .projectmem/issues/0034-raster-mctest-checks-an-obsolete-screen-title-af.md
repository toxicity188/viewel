# #0034 Raster MCTest checks an obsolete screen title after Canvas moved titles into the body.

- 2026-12-12T05:56:31Z `issue`: Raster MCTest checks an obsolete screen title after Canvas moved titles into the body. [verification/mctest/raster-scenario.py:65]
- 2026-12-12T05:57:27Z `attempt`: Checked dialog class and body instead of title. Map clicks and origins pass. Profile row glyphs still absent. (partial)
- 2026-12-12T05:58:59Z `attempt`: Restarted fixture with offline skin enabled and used GUI scale for portrait sampling. All profile and map checks passed. (worked)
- 2026-12-12T05:59:02Z `fix`: raster-scenario.py verified 64 Kai colors, four map origins, marker click and two states on 26.4 build 64, GUI scale 2.
