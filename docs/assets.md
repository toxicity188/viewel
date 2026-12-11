# Bitmap assets

A bitmap provider reads one or more source cells from a PNG sheet. A cell can cover the whole image or a manifest `region` of four integers in source x, y, width, height order. Cells must fit inside the image. The sheet can be larger than one cell.

Source cells accept up to 256 pixels per axis, including transparent padding. Reducing displayed height does not reduce the source cell. This limit matches the observed Minecraft 26.4 font texture boundary. The catalog accepts up to 256 sprites, 1 MiB per compressed image, 16 MiB of compressed input, and 1,048,576 decoded source pixels across entries. [Client boundary result](client-testing.md#bitmap-boundary-on-264)

Set `height` and `ascent` to choose display metrics independently of the source cell. Ascent must be at most display height. The three-argument `BitmapFont.compile` keeps the source height when an entry has no display override. Advance is one pixel plus the rounded scaled width to the rightmost visible source column. Transparent left padding contributes to that width. Use signed space glyphs for cursor positioning.

Use `BitmapFont.plates` for separately sized cells, `BitmapFont.referenceCells` for existing textures, and `NineSlice.tile` to preserve corners and repeat interior regions. The reference journal composes its 352×224 panel from two narrower plates and reuses button and progress textures. The [asset manifest](../test-plugin/src/main/resources/journal/assets.yml) supplies explicit code points and display variants.

When arranging an image called `gem` at height 28, the Paper catalog can use `gem_28` before looking up the base sprite. The glyph keeps its aspect ratio. Width reserves layout space.
