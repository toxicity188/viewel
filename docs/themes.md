# RPG journal theme

The bundled scene theme is `rpg`. Its panels, button skins, slots, icons and progress segments come from [the journal catalog](../test-plugin/src/main/resources/journal/assets.yml). A nine-slice tile supplies the dark panel and brass border. Font glyphs draw the reusable skins; localized labels, attributes, equipment, progress and actions come from the live view.

Define a host `PaperCanvas` with a revision, player readiness check, sprite resolver, signed-space resolver, item icon resolver and icon advance function. Supply actual advances from the compiled font. Pass the style to the Paper builder. A custom skin must provide the glyph names and metrics the renderer consumes. Unknown theme IDs fail compilation. The implementation currently provides one layout/skin vocabulary.
