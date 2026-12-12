# #0023 Investigate repetitive public API assembly and transaction-safe equipment enhancement in the reference journal, including client regressions.

- 2026-12-12T00:25:39Z `issue`: Investigate repetitive public API assembly and transaction-safe equipment enhancement in the reference journal, including client regressions. [test-plugin]
- 2026-12-12T00:30:59Z `attempt`: Initial API compile failed because unnamed lambda parameters require source 22, while api targets 21. Use named parameters. (failed)
- 2026-12-12T00:32:12Z `attempt`: Named lambda parameters restored Java 21 compilation. API and resource-pack tests passed and test-plugin compiled with the new bitmap, GUI animation and Paper builders. (partial)
- 2026-12-12T00:34:39Z `attempt`: ProfileBundleTest rejected animation.canvas.elements[39].selected. CanvasCodec uses value for a selected state. (failed)
- 2026-12-12T00:35:37Z `attempt`: Canvas selection via value passed Gaml and Paper startup. Standalone profile render test still needs the forge host context supplied to Lexel. (partial)
- 2026-12-12T00:59:52Z `attempt`: Supplied Lexel fixture values, tested typed factories, snapshots, resource builders and the guarded forge transaction. English and Korean client scenarios passed. (worked)
- 2026-12-12T00:59:55Z `fix`: Clean build, 51 tests, Javadoc, both Gradle metadata and POM-only consumers passed. MCTest on Paper 26.4 build 61 verified repeated clicks, success, failure, retry, shared stats and stale callbacks after close. Final 108009-byte pack contains 493 bitmap glyphs.
