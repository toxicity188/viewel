# Canvas themes

A theme maps semantic sprites, signed spaces, and item icons to assets in the applied pack. The reference plugin registers the `rpg` theme. Its [asset manifest](../test-plugin/src/main/resources/journal/assets.yml) includes the panel, button skins, slot frames, icons, and progress segments.

Build a `PaperCanvas` with your revision, player readiness check, and glyph resolvers. Supply advances from the compiled font. Pass the style to `PaperViewel.Builder.canvas`. A custom theme supplies assets for the same widget vocabulary. Unknown theme IDs fail compilation.

See [JournalPack](../test-plugin/src/main/java/io/github/toxicity188/viewel/demo/JournalPack.java) for a complete example of building a style and offering its pack.
