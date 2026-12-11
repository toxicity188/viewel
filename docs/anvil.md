# Anvil text input

Use `renderer: anvil` to edit one string inside the current session. Start with the [Container and Anvil bundle](renderers.md#container-and-anvil). Include exactly one text field, one Submit button, and one Cancel button. Button order and the input ID are independent. Choose Native for forms with several fields.

Click the output slot to submit, or press Escape to cancel. The editor initializes from the last validated draft or the configured initial value. Viewel validates input as literal text and leaves the editor open on validation failure. Explicit refresh and background invalidation preserve active editing. The renderer treats a foreign inventory replacement as loss of ownership.

To add a title ornament, set both `theme` and `background` in `renderer-options`. The background names a sprite in the corresponding `PaperCanvas` mapping. The renderer uses the plain title when the matching pack revision is unavailable. The input, slots, and inventory keep their native positions.

In Java, select the same provider with `new Presentation.Extension<Player>("anvil", null)` and attach it to a logical template with `withPresentation(settings, null)`. The private AnvilGUI adapter is bundled in `viewel-paper`. See the [runtime matrix](compatibility.md#server-runtime-and-client-evidence) for observed coverage.

Try **Edit name** from `/vieweltest container`. The demo's shared Save callback updates the name and returns to the parent chest. [Actual English client capture](design-comparison/anvil-26.4-en.jpg)
