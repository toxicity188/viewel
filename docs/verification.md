# Verification levels

## README examples on 20876e2

The examples were checked against local Viewel 1.0.0 publications with JDK 25. Gradle compiled the [starter plugin](getting-started.md) and both [README snippets](../README.md#quick-start). Maven 3.9.6 compiled the starter using the [Maven dependencies](installation.md#maven). These checks used local artifacts and did not verify remote publication.

With Bukkit and the session mocked, the example test compiled the YAML, rendered the player's name, invoked the callback twice, and checked that the level appeared and disappeared. It also checked both refresh calls, the named reference, and the inline template's title and Close button. The seven reference plugin tests passed separately. The [client run](client-testing.md#readme-showcase) covered the demo, not the starter plugin.

## 1.0.0 documentation verification

The release documentation was checked against master at `3631f68` with Temurin 25.0.4.1 and Gradle 9.9.4. The existing client results below describe earlier recorded runs.

| Check | Result |
| --- | --- |
| `./gradlew clean test check build javadoc` | Passed. The API, Paper, resource-pack, and demo modules ran 46 tests with no failures. Javadoc generated for all four modules. |
| Local verification publication | Published `viewel-api`, `viewel-resource-pack`, and `viewel-paper` version 1.0.0 to `build/verification-repo`. Binary, source, and Javadoc archives contain the license and third-party notice. Library archives contain no plugin descriptor. The demo archive contains its descriptor and bundled views. |
| Independent consumers | `./gradlew -p verification/consumer run` passed with Gradle module metadata and again with `-PpomOnly --rerun-tasks`. |
| Installation examples | The starter plugin compiled in separate Gradle and Maven 3.9.6 projects using the README dependency declarations and local artifacts. |
| Guide examples | Extracted Java examples compiled. Seven YAML bundles bound through gaml and loaded through the Paper engine with platform boundaries mocked. The plugin descriptor, bitmap manifest, font metrics, raster, pack merge, and focus overlay metadata were checked separately. |

No new Minecraft client run was performed for this documentation change. See [client testing](client-testing.md) and the [Anvil verification record](history/anvil-verification.md) for recorded runtime evidence.

## Runtime acceptance checks

The automated tests exercise state ownership and YAML compilation. Compiling the Paper module verifies linkage at compile time. The following checks require a Paper server and a real client.

| Interaction | Expected observation |
| --- | --- |
| Open profile, select equipment, then go back | Parent frame returns with its locals. |
| Press Escape, then invalidate state | The closed screen stays closed. |
| Open another plugin's screen, then invalidate or close Viewel | The foreign screen remains visible. |
| Type text, then invalidate equipment | The engine does not replace the input dialog. |
| Submit a stale or repeated callback | No action runs on the replacement frame. |
| Quit, disable the host, or wait five minutes | Logical session closes and callbacks become inactive. |

The 26.3 client run verified navigation, Escape, inventory preservation and editing during invalidation. See [client testing](client-testing.md) for measurements and outstanding scenarios. For Folia results, see [region verification](client-testing.md#folia-region-verification). Spigot remains unverified.

## Journal acceptance run

The journal regression used Paper 26.4 build 58, Minecraft 26.4 and JDK 25. Eighteen JUnit tests passed. The local Maven verification repository contained API, resource-pack and Paper artifacts. Independent consumers ran with Gradle module metadata and POM-only resolution. The English and Korean MCTest scenarios exercised live navigation and equipment. The comparison fixture supplied reproducible design data separately. [Measured results, actual frames and reproduction](design-comparison/README.md)

## Stage 1 API verification

The baseline used checkout `14b8b04`. The tested fixture ran Paper 26.4 build 58 and Minecraft 26.4 with Fabric Loader 0.20.1, Fabric API 0.169.3+26.4 and MCTest Fabric 26.4.0.1. The stdio bridge was 0.4.0. Java was Temurin 25.0.4.1 and Gradle was 9.9.3. The build uses Paper API 26.4 build 56 alpha, gaml, Lexel and Itemel 1.0.0, and demo AnvilGUI 1.10.13-20261012.033955-1.

- Gradle `clean test check build javadoc` passed. The test reports contain 22 tests with zero failures.
- The independent Java consumer compiled and ran with both Gradle metadata and POM-only resolution from the workspace verification repository. The library binary, source and Javadoc archives contain the project license and third-party notice. Library archives contain no plugin descriptor. The Paper binary includes relocated AnvilGUI and its version wrappers.
- The seven-route MCTest scenario passed in English and Korean and the final callback build was checked again in Korean. The equipment actions reported attack 7.0 and armor 8.0 in both the server state and live attributes. The scenarios exercised rename, animation, async retry and error, list pages, Escape, and vanilla inventory replacement.
- The isolated AnvilGUI scenario passed blank and overlength retry, 16-unit submit, literal Unicode with markup characters, cancel, repeated edits, session replacement, disconnect and inventory conservation. The captured rename screen was an actual Anvil screen.
- Pack tests covered failed candidate reload, the existing session's native fallback after a changed pack mapping, Canvas in a new session, failed download and same-session recovery. A Minecraft command opened an external notice dialog and the client still displayed it after Viewel invalidation.
- The comparison scripts ran at 1280×720 with GUI scale 2. Button and visual measurement files were byte-identical between the two runs. The existing reference screenshots and comparison documents remain available in the repository.

The active fixture ZIP was 46,613 bytes and has SHA-1 `7e0648749a9b834e120904b43173601e00277487` in both runs. It contains 126 entries, one font, 163 bitmap providers, 1,309 bitmap glyphs and one space provider. Its local path is `test-plugin/run/plugins/ViewelTest/7e0648749a9b834e120904b43173601e00277487.zip`. This fixture also retains the older 16,469-byte ZIP documented in the original client run.

New run logs and measured captures are under the ignored `verification/mctest/artifacts/` directory. The detailed renderer tests exercise configured extension compilation, detached generic configuration and a fake handle. The live tests exercise the built-in renderers. Live extension disposal and direct stale-token replay were not exercised. The stage did not repeat the 26.3 client run.
