# Try the Viewel reference plugin

The reference plugin is a runnable RPG journal and a set of examples for plugin authors. Start an isolated Paper 26.4 server with JDK 25 and `./gradlew :test-plugin:runServer`. Review and accept Minecraft's EULA for that local server. Join with a matching client and the `vieweltest.use` permission.

![The RPG journal in a Korean Minecraft client](../docs/screenshots/profile-ko.jpg)

## Explore the journal

| Try | What to observe |
| --- | --- |
| `/vieweltest` or `/vt` | Open Profile. Accept the optional pack to see Canvas. Decline to use Native. |
| **Stats** and **Equipment** | Read live attributes and six equipment slots. The demo toggles marked items in empty slots on the disposable player. |
| **Edit name** | Validate a native text input, then return to Profile with the saved name. Cancel preserves the previous value. |
| **Enhance** | Spend two session-only materials. Watch progress and the result appear automatically over 60 ticks. Open **Stats** to see the committed values. |
| **Async data** and **List** | Retry a load and page through the list. |
| `/vieweltest container` | Open a read-only chest with live item updates. Choose **Edit name** for the Anvil renderer. |
| `/vieweltest raster` | Move a marker across four map tiles. The new sample uses the same applied pack. |

Only the forge uses [automatic Dialog sends](../docs/sessions.md#automatic-presentation). Escape may reopen it during playback. Run `/vieweltest end` during forging to see the committed result logged once. A successful result send removes that fallback. Other Dialogs use explicit actions. The chest can update its owned slots in place.

See the [client captures](../docs/client-testing.md#equipment-enhancement-and-alignment) for the four enhancement states and equipment alignment.

## Reuse the examples

- [profile.yml](src/main/resources/profile.yml) contains the localized bundle, renderer settings, actions, forms, and layouts.
- [ViewelTest.java](src/main/java/io/github/toxicity188/viewel/demo/ViewelTest.java) registers Lexel and Itemel, custom providers, computed values, equipment invalidation, and asynchronous callbacks.
- [JournalPack.java](src/main/java/io/github/toxicity188/viewel/demo/JournalPack.java) builds and offers the pack and supplies glyph metrics and raster icons. The demo serves only its content-addressed ZIP on loopback.
- [ContainerProbe.java](src/main/java/io/github/toxicity188/viewel/demo/ContainerProbe.java) wraps a renderer through the public SPI and tests owned updates. Open it with `/vieweltest container-probe`.

See the [user guide](../docs/README.md) to adapt these examples to your own plugin.

## Development fixtures

Use `-Pmctest26_3` for the separate 26.3 fixture. `/vieweltest fixture` opens comparison data and alternates success and failure starting with success. Use `/vieweltest playback` for the original eight-frame controls or `/vieweltest playback-fixture` followed by `/vieweltest sample-frame` for a predictable frame. `debug`, `probe`, `invalidate`, `refresh`, `burst`, `pack-fail`, and `pack-reload` exercise diagnostics and refresh or pack lifecycle behavior. See the [client test record](../docs/client-testing.md) and [visual comparison captures](../docs/design-comparison/README.md).
