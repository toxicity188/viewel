# Raster framebuffer and cost measurements

These are lossless MCTest framebuffer captures on Minecraft 26.4, Paper build 58,
Fabric MCTest 26.4.0.1 and the 0.4.0 stdio bridge. The window was 1280×720 at
GUI scale 3. All services listened on loopback. The pack was 103733 bytes with
SHA-1 `75f3cd6f48def16c8d799dc8dc8c012f5ce446b6`.

- [Profile](raster-profile.png) uses the offline tester's UUID-selected vanilla
  wide Kai PNG from the local client as the optional test input. The profile
  contained all eight raster row characters. All 64 face and hat sample colors
  matched the composited source at a logical width of 48.
- [Initial maps](raster-before.png) and [maps after clicking Move player](raster-after.png)
  show the existing Canvas renderer placing four matrices at framebuffer origins (399, 255), (441, 255), (555, 255)
  and (669, 255). Both captures passed cell-by-cell checks of land, water, marker,
  transparency and relative spacing. The red marker shifted 9, 18, 9 and 9
  framebuffer pixels horizontally. The marker text provider changed from Marker 0 to Marker 3 through a Canvas action. The pack SHA-1 matches the preceding implementation.
- [Render costs](costs.csv) records 250 warm-up renders and 1000 measured renders
  per input, on JDK 25, with a standalone font compiled for each measured size.
  JSON byte counts include UTF-8 style and glyph data. Serialization uses 50 warm-up and 250 measured serializations of the last frame,
  timed separately from rendering. Both timings exclude font compilation, network transport and the client. Timings are
  single-run observations and vary with JIT compilation and machine load.

The demo pack shares 32 rows at scale 1, 16 at scale 2 and 8 at scale 6.
Tests also merge equal-height atlases across scales. The offline profile check
does not exercise a live Mojang texture download.

On the separate Native regression, the explicit refresh on Paper build 58
produced two sends where the scenario expected one. This was also observed on
unmodified master at `a0fd103` during the original PR verification.
