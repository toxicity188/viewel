# #0033 Measure lossless raster run merging, RGB grouping and Adventure 5.2.0 compaction across Canvas output.

- 2026-12-12T05:52:34Z `issue`: Measure lossless raster run merging, RGB grouping and Adventure 5.2.0 compaction across Canvas output. [verification/mctest/RasterCosts.java]
- 2026-12-12T06:01:53Z `attempt`: Grouped up to 64 RGB values. Checker 64 JSON fell to 13,995 bytes, but gem has 82 colors and Solid 64 paint regressed. (partial)
- 2026-12-12T06:04:46Z `attempt`: Merge rows with cached moves and repeat pairs. RGB grouping cut gem 64 to 22,201 bytes. RasterTest and Paper tests passed. (worked)
- 2026-12-12T06:11:23Z `attempt`: Separate JVM probes gave inconsistent random serialization and first-sample JIT outliers. Move variant timings into the same JVM. (partial)
- 2026-12-12T06:13:41Z `attempt`: Interleaved 5 variants per input in one JVM. 125 rows passed checks. All historical JSON sizes match and 18/20 raster totals dropped. (worked)
- 2026-12-12T06:14:40Z `fix`: 72 tests, Javadoc, EN Canvas and raster MCTest passed. Zero RGB crop differences on 26.4 build 64. Checker 64 JSON dropped 90.531%. [docs/raster-verification/README.md]
