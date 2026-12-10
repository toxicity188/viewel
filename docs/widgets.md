# Journal widgets

Scene elements project the current view's visible output. `index` is zero-based in the rendered body or button list. Keep projected elements in a predictable order when applying conditions or repeat/pagination.

| Element | Source and behavior |
| --- | --- |
| text | Body component or `value: title`. A long line becomes an ellipsis with the full component in its tooltip. |
| image, panel | Named sprite. The default journal panel combines two plates for the 352×224 scene. |
| button, icon-button, checkbox, tab | Project a compiled button and its tooltip. A Boolean context key in `enabled` controls interaction, and `value` selects the active skin. Icon buttons can prefix a named sprite. Checkboxes show `[x]` or `[ ]`. Tabs use the selected skin. |
| item-slot | Takes count and hover data from the actual ItemStack. A host resolver supplies the icon. The demo uses a player head object for a known profile and a placeholder for an empty equipment position. |
| progress | Reads a numeric context key in `value`, clamps to 0–1 and tiles the fill and track. |
| spacer | Reserves layout space without rendering. |

An optional `visible` key hides any element unless its context value is true. Native callbacks remain authoritative. Native text input uses its original field, length limit and submit/cancel actions. The renderer measures default ASCII and estimates Hangul/other character widths; arbitrary styled or custom-font text can differ. A sprite is a flat icon, independent of item model rendering.

Canvas item slots reserve space for the count and ask the sprite resolver for a smaller height when the first icon exceeds the available width. Register a fitting smaller variant or a compact base icon. A slot still obtains the tooltip from its owned stack. The journal uses a named Itemel placeholder for empty equipment.

### Player portraits

The demo reads `portrait-size` from `plugins/ViewelTest/config.yml` during startup. The default is 48 logical pixels. Supported values are 8, 16, 24, 32, 40 and 48. Slot width and height still bound the icon. For standard Mojang skins, the demo reads the face and hat from the player's skin off the server thread, then uses eight shared white font masks and Adventure colors to draw the face. The temporary colored component is cached for the connection. No player-specific pack is needed. If the texture download fails, the native head object preserves the player's identity at its vanilla size. Profiles without a skin use a sized vanilla default face.
