# Raster framebuffer and cost measurements

## Lossless composition on 26.4 build 64

[Full results](costs.csv) cover 20 rasters and five mixed scenes. All 12 original
JSON sizes and immediate child counts reproduce on commit `2a849b8`. The new node
count includes the root. At every size the selected raster used fewer nodes and
bytes. Total time fell for 18 of 20 inputs. Random RGB took 3.514% longer at
32 and 0.176% longer at 64. Its distinct colors leave little room to merge.

| 64 × 64 input | Nodes before / after | Space glyphs before / after | JSON bytes before / after | Bytes saved | Total µs before / after | Time saved |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Empty | 2 / 1 | 1 / 1 | 150 / 137 | 8.667% | 7.132 / 6.290 | 11.806% |
| Solid | 66 / 1 | 4,159 / 4,159 | 26,704 / 24,915 | 6.699% | 39.134 / 22.521 | 42.452% |
| Checker | 4,098 / 2 | 4,159 / 505 | 147,792 / 13,995 | 90.531% | 1,255.149 / 62.033 | 95.058% |
| Random RGB | 4,098 / 4,096 | 4,159 / 4,159 | 147,792 / 147,777 | 0.010% | 1,711.879 / 1,714.887 | −0.176% |
| Journal gem | 514 / 82 | 3,016 / 3,657 | 33,179 / 22,201 | 33.087% | 171.424 / 54.894 | 67.978% |

### How the renderer chooses

The scan-order path joins consecutive visible runs of the same RGB across
transparent gaps and row boundaries. It folds the first color into the styled
root and the final movement into the last run. Each font reuses its immutable
style, signed advances and repeated row pairs. Empty rasters advance the full
width. The renderer skips alpha zero and uses exact RGB for every other alpha.

The grouped path keeps one buffer per RGB in first-seen order. A row mask
paints one disjoint cell per glyph. Moving the cursor before each run lets the
renderer change color order without changing cell positions. The renderer counts
the scan-order length during the same pass and includes the final movement in
both lengths. Each extra private-use character costs three UTF-8 bytes. Each
removed sibling saves at least 26 bytes including its separator in the tested
serializer. If extra movement exceeds this conservative allowance, the renderer
replays in scan order. It also stops probing on a new color after at least
16 distinct colors when there is less than one merged run per 16 colors.
This heuristic can miss savings in a later repetitive region. It avoids building
two component trees or serializing candidates during rendering.

For Checker 64, scan order alone used 145,887 bytes. Grouping reduced that to
13,995. For the gem, grouping added 641 spaces over scan order but removed 406
nodes. The sparse scale-15 unit case keeps scan order because grouping would
add 15 spaces to save one color.

### Adventure and Canvas

The released Adventure API 5.2.0 source in `ComponentCompaction.java` recursively
removes inherited style duplicates, collapses empty wrappers and joins adjacent
text with matching effective styles. On the old Checker 64, a post-render
`compact()` saved 1.279% of JSON while increasing total time by 46.869%.
On the selected rasters it saved no additional bytes in these samples.

The 32 × 32 mixed probe wraps each raster with a sprite, signed spaces, two
eight-tile button strips, a split text label, clicks and hover text. It isolates
Adventure composition from Paper layout, binding and transport. Columns below
show total microseconds with the selected raster in every case.

| Input | Page without compaction | Raster only | Whole page | Completed strips |
| --- | ---: | ---: | ---: | ---: |
| Empty | 9.638 | 9.519 | 7.905 | 7.726 |
| Solid | 13.911 | 12.877 | 11.673 | 11.186 |
| Checker | 24.501 | 24.663 | 23.715 | 23.160 |
| Random RGB | 451.835 | 580.458 | 556.794 | 426.507 |
| Journal gem | 59.914 | 70.386 | 66.718 | 55.505 |

Compacting each completed strip saved 33 nodes and 1,086 bytes per fixture.
Compacting the entire page saved another node and 51 bytes but walked the
raster again. Paper therefore compacts each button strip after binding its
events and each assembled progress bar. It leaves unrelated text, items and
measured images alone. The fixture times strips directly. Progress bars share
the same tile composition and were checked in the profile framebuffer.

### Reproduction

Use Windows PowerShell 7, JDK 25 (Temurin 25.0.4.1 here), the Git history
including `2a849b8`, and the [local 26.4 fixture](../client-testing.md) libraries
in `test-plugin/run/libraries`. This run used Adventure API and Gson serializer
5.2.0 with Gson 2.15.0. Stop the game and server before measuring.

```powershell
.\gradlew.bat :resource-pack:jar
pwsh -NoProfile -File verification/mctest/raster-costs.ps1
```

The script compiles renamed copies of the baseline and the current scan-order
path under `verification/mctest/artifacts/costs/reference`. The production class
comes from the built JAR. The script writes `verification/mctest/artifacts/costs/costs.csv`.
It uses a single JVM with `-Xbatch -Xms512m -Xmx512m`. Each font uses the input
height, scale 1, key `test:map` and first row U+E100. Inputs are transparent,
white, red/green checkerboard, opaque Java Random RGB with seed 188, and
nearest-neighbor samples of the original 16 × 16 [journal gem](../../test-plugin/src/main/resources/journal/gem.png).

An unreported 16 × 16 pass exercises every path. Each case warms up with 250
renders and 50 serializations per variant. Five rounds rotate the starting
variant. Each round averages 1,000 renders including selection and compaction,
then 250 serializations of the last frame. Total time sums the two median
round means. Timings exclude font compilation, input preparation, counting,
UTF-8 encoding, network transport and client rendering. Small differences can
vary with JIT compilation, garbage collection and system load.

The CSV records all nodes including the root and hover text leaves. Glyphs
count painted text code points and signed space glyphs, excluding line breaks
and hover payloads. Space glyphs are a subset. Savings use the same size and
pattern's `baseline,raw` or `baseline,page` row. Negative values indicate growth.
`ordered` disables grouping. `selected` includes the selection cost. `compact`
applies to the raw raster. Scene modes are `page`, `early`, `final` and `strip`
in the table's column order.

### Framebuffer and interaction checks

Both local runs used Paper 26.4 build 64, Minecraft 26.4, Fabric MCTest
26.4.0.1, bridge 0.4.0, English, 1280 × 720 and GUI scale 2. Both received
`SUCCESSFULLY_LOADED` for the same 108,300-byte journal ZIP with SHA-1
`6a35c58c49d0bfcf4769203dd51ba68d0ed248b1`. The offline tester supplied no
downloadable texture. The local wide Kai fixture exercised face and hat blending.

Run the [offline portrait fixture](../client-testing.md) with the default
48-pixel portrait. Start the server with the fixture enabled, connect, apply
the journal pack and run these checks from the repository root.

```powershell
python verification/mctest/raster-scenario.py path/to/fixture.png
node verification/mctest/canvas-scenario.mjs --trace
```

Preserve the three PNGs from `verification/mctest/artifacts/raster` before
switching builds. Compare RGB crops with Pillow using the same pointer position.
All regions below had zero differing pixels between baseline and selected builds.
Coordinates are framebuffer pixels with exclusive right and bottom edges.

- Profile panel `(288,126,992,574)`, including its 96 × 96 portrait at `(350,260)`
  and both progress bars.
- Both map states at `(480,170)`, `(508,170)`, `(584,170)` and `(660,170)` with
  dimensions 16 × 16, 64 × 64, 64 × 64 and 48 × 24, including transparent corners.
- Button and tooltip region `(480,246,702,296)`. Clicking Move player changed
  Marker 0 to Marker 3 and moved the markers by 6, 12, 6 and 6 pixels.

The English Canvas scenario passed navigation, equipment, native input,
enhancement, playback, async, pagination, Escape and stale submission checks.
This run covers one locale, one scale and one Paper build.

## Historical run on 26.4 build 58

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
- [Render costs](historical.csv) records 250 warm-up renders and 1000 measured renders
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
