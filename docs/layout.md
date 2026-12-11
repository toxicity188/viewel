# Canvas layout

A scene is 64–512 GUI pixels wide and 16–512 pixels high. X coordinates use integer pixels. Y origins align to nine-pixel text rows. Rectangles include the left and top edges and exclude the right and bottom edges. Minecraft scrolls the Dialog body when it exceeds the viewport.

Use `absolute` or `stack` groups for explicit child offsets. A `row` advances horizontally, a `column` advances vertically, and a `grid` divides the available width into equal columns. Set explicit child widths in rows. Groups use integer `padding`, `margin`, and `gap`. Horizontal anchoring accepts `start`, `center`, and `end`.

Keep elements inside the scene. Interactive rectangles must be disjoint and project each action at most once. Compilation limits nesting to 16 levels, input to 512 nodes, and final output to 256 elements. See the [minimal Canvas declaration](renderers.md#native-and-canvas) and the reference bundle's `profile` scene for positioned elements and groups.

From Java, pass a resolved `CanvasLayout` to `ViewBuilder.canvas(layout)`. The standalone gaml binding for `CanvasLayout` stores arranged elements. Round-trip the containing `ViewDefinition` to preserve source group nesting.
