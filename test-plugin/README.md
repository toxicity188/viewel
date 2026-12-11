# Viewel reference plugin

Run `./gradlew :test-plugin:runServer` for the primary 26.4 target. The separate 26.3 client fixture uses `-Pmctest26_3`. Use `/vieweltest` with the permission `vieweltest.use`. The profile bundle lives in [profile.yml](src/main/resources/profile.yml).

Profile shows the player head, account and session display names, live health, maximum health and level. Stats reads real attack damage, armor, attack speed, movement speed and maximum health. Equipment reads all six slots through an item provider. An empty slot displays a labeled pane. The toggle equips a marked diamond sword and chestplate only if both slots are empty; toggling again removes the player's marked pair. These are real inventory changes in the disposable world.

The editor updates a session-local display name. Save validates up to 16 UTF-16 units; Cancel discards the draft. The animation page combines eight Itemel templates, a text frame index and eased progress. The async page demonstrates delayed success, failure and retry. Use Refresh to present current results. The library coalesces logical invalidations and avoids unsolicited native dialog replacement.

Use `/vieweltest debug` for session identity, frame locals, counters and authoritative attribute comparisons. The permission-gated subcommands `invalidate`, `refresh` and `burst` exercise coalescing and bounded explicit presentation. See the [client testing guide](../docs/client-testing.md) for setup, multiplayer results and remaining coverage.

## Canvas fixture

Use `/vt` or `/vieweltest` to open Profile. Use `/vieweltest pack`, accept the optional pack and run `/vt` again for the journal. With no pack the native profile remains available. Profile links to Stats, Equipment, Editor, Animation, Async and List. Editor always opens a native input. Use Save or Cancel to return to the parent frame. Stats and Equipment share current attributes and equipment changes. The equipment button installs/removes the marked demo set on the disposable test player.

Use `/vieweltest debug` to compare logical session identity, frame state, render/send counters and live attributes. `/vieweltest probe` opens two independent glyph callbacks. `/vieweltest pack-reload` compiles a pack candidate, replaces the definition/style pair and offers the candidate pack. To test a different mapping, copy the bundled journal assets to the plugin data folder's `journal/` directory and change explicit codepoints in its `assets.yml`. A failed candidate leaves the previous host running.

The journal host serves only its content-addressed ZIP on a random loopback port. The game client, server, temporary captures and logs live in ignored development directories. No client mod is required by the plugin.

## Comparison data

Run `/vieweltest fixture` after accepting the pack for Steve at level 28 with full health and 68% XP. This session overlays sample values. Run `/vieweltest` for live attributes. Equipment still changes the disposable player’s real equipment. Use `/vieweltest sample-frame` in fixture Animation to present the running clock at the third frame of its second cycle. See the [capture matrix](../docs/design-comparison/README.md).

Use `/vieweltest raster` to compare 8×8, 16×16, 32×32 and 24×12 maps.
The 16×16 grid uses two logical pixels per cell. Click **Move player** to
update the current frame through its Canvas action. The tile images and the marker label share this state and the same applied pack.
