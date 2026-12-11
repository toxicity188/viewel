# Canvas widgets

Scene elements project current view content. An `index` is zero-based in the visible body or action list after conditions and repeats resolve. Keep those positions stable or arrange the scene around the filtered list.

| Element | Content |
| --- | --- |
| `text` | Body component, the title, or a named caption. |
| `image`, `panel` | Named pack sprite or measured image. |
| `button`, `icon-button`, `checkbox`, `tab` | A compiled button and tooltip. An `enabled` Boolean context key gates interaction. Selected controls can use a different skin. |
| `item-slot` | A host-resolved icon with the count and tooltip from the item stack. |
| `progress` | A numeric context key in `value`, clamped to [0, 1]. |
| `spacer` | Reserved layout space. |

An optional `visible` context key hides an element unless its value is true. Guards are checked again when an action runs. See the reference bundle's `animation` scene for conditional playback controls and progress.

Item icons are flat sprites or measured components. The item stack supplies its own tooltip. If an equipment position must still show when empty, return a placeholder item as in the journal. The demo can draw player portraits from reusable raster fonts and caches skin data per connection. See [the reference plugin](../test-plugin/README.md).
