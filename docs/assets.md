# Bitmap assets and the 256-pixel boundary

The bitmap provider has three independent sizes. The PNG is a sheet, a glyph occupies one source cell, and the JSON `height` defines its displayed height in logical pixels. Minecraft 26.4 uses a 256×256 font texture page. Viewel accepts source cells up to **256 pixels on each axis**, inclusive. Transparent padding still occupies source texture space. Lowering display height cannot make a 257-pixel cell fit.

Use an explicit private-use codepoint for each sprite so adding a sprite does not renumber existing ones. A source entry can select a region from a larger PNG:

```yaml
shield: {png: equipment.png, codepoint: 57701, region: [256, 0, 256, 256]}
```

The four region values are source x, y, width and height. Without a region the entire PNG is one cell. Region coordinates must lie inside the image. The loader checks the image format, source path and decoding budget. A catalog admits 256 sprites, 1 MiB per compressed image, 16 MiB of compressed input and 1,048,576 decoded source pixels across entries.

```java
var sprites = catalog.load(assetDirectory);
var font = BitmapFont.compile("rpg", sprites, 512, 7);
```

The last two arguments are display height and ascent. Display height is positive; ascent must be at most display height. The three-argument overload keeps the original cell height. Equal-size cells share one generated bitmap sheet, which may itself exceed 256 pixels. Advance is one plus the rounded product of visible source width and scale. Visible width includes transparent space to the left of the rightmost nontransparent column. Empty glyphs are rejected. Signed space advances move the cursor independently of the cell.

For a 352×224 panel at original resolution, the journal composes two 176×224 cells with a one-pixel negative advance between them. Its buttons and progress segments use separate reusable textures. See the [real-client boundary test](client-testing.md#bitmap-boundary-on-264).

## Display size and external sheets

Set `height` and `ascent` on an asset to choose bitmap display metrics independently of the source cell. For example, `gem_28: {png: gem.png, codepoint: 59150, height: 28, ascent: 7}` reuses the source raster. Paper’s sprite catalog looks for `gem_28` when arranging image `gem` at height 28, then falls back to the base sprite. Width reserves layout space and a glyph retains its aspect ratio. The compiler groups compatible metrics and can share plate texture bytes. Use `BitmapFont.referenceCells` for sheets already supplied by the client. Default skin faces use this path.
