# Viewel reference plugin

Run `./gradlew :test-plugin:runServer` for the primary 26.4 target. The separate 26.3 client fixture uses `-Pmctest26_3`. Use `/vieweltest` with the permission `vieweltest.use`. The profile bundle lives in [profile.yml](src/main/resources/profile.yml).

Profile shows the player head, account and session display names, live health, maximum health and level. Stats reads real attack damage, armor, attack speed, movement speed and maximum health. Equipment reads all six slots through an item provider. An empty slot displays a labeled pane. The toggle equips a marked diamond sword and chestplate only if both slots are empty; toggling again removes the player's marked pair. These are real inventory changes in the disposable world.

The editor updates a session-local display name. Save validates up to 16 UTF-16 units; Cancel discards the draft. The animation page combines three Itemel templates, a text frame index and eased progress. The async page demonstrates delayed success, failure and retry. Use Refresh to present current results. The library coalesces logical invalidations and avoids unsolicited native dialog replacement.

Use `/vieweltest debug` for session identity, frame locals, counters and authoritative attribute comparisons. The permission-gated subcommands `invalidate`, `refresh` and `burst` exercise coalescing and bounded explicit presentation. See the [client testing guide](../docs/client-testing.md) for setup, multiplayer results and remaining coverage.
