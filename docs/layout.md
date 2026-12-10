# Canvas layout

The root has a width of 64–512 GUI pixels and a height of 16–512. Element origins must fall on a native nine-pixel text line vertically. X positions use integer pixels. Rectangles include their left/top edge and exclude their right/bottom edge. Group or viewport overflow is an error. The native dialog scrolls the entire body when it exceeds the viewport.

An `absolute` or `stack` group places children at local x/y offsets in declaration order. A `row` advances horizontally; a `column` advances vertically. A `grid` divides available width into equal columns and advances each row by its tallest child. Uniform integer `padding` insets a group's content, `margin` insets a child and `gap` separates adjacent cells. Horizontal `anchor` accepts `start`, `center` or `end`. Set explicit widths in a row. There is no free-form clipping or drag input.

```yaml
canvas:
  width: 352
  height: 224
  elements:
    - type: grid
      columns: 2
      width: 320
      height: 54
      gap: 9
      children:
        - {type: button, index: 0, height: 18}
        - {type: button, index: 1, height: 18}
```

Interactive rectangles cannot overlap or project the same action twice. The compiler limits groups to 16 levels, visits at most 512 nodes and emits at most 256 elements.

`ViewelGaml.registerDefinitions` also binds `CanvasLayout`. Its standalone representation contains the theme and the arranged rectangles. To preserve original group nesting, round-trip the containing `ViewDefinition`. In Java pass the same layout to `ViewBuilder.canvas(layout)`.
