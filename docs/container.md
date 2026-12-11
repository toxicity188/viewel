# Chest containers on Paper

Select the built-in `container` renderer with one to six rows. Renderer options bind to records through gaml when the view compiles. Map each unique zero-based chest slot to an index in the rendered body. The optional `button` references the rendered action list. The optional `lore` references a text body for a detail line. Keep these indices valid for every rendered frame.

```yaml
renderer: container
renderer-options:
  rows: 1
  background: chest_header
  slots:
    - {slot: 4, body: 0, button: 0}
title: Journal
body:
  - {type: item, item: {material: 'minecraft:name_tag'}}
buttons:
  - {label: Edit name, action: {type: push, target: rename-anvil}}
```

Items pass through the existing provider registry, including Itemel. The renderer clones each stack before setting its button label or lore. A text body appears as a named paper item. The title is an Adventure component. With the matching pack revision applied, signed space glyphs position the optional bitmap behind it. The inventory uses its ordinary title when opened without that revision. The engine reopens the owned chest when its composed title or the revision used by its title glyph changes. A pack loss removes the decoration. A plain chest keeps its menu when a revision change has no effect on the title. Existing sessions keep their compiled pack mapping.

Left and right clicks on mapped top slots invoke the existing action on the next owner-thread turn. The listener cancels movement throughout the open menu, including player-inventory clicks and drags. The current top holder and displayed request guard deferred callbacks. While a click awaits dispatch, the handle defers refresh and accepts one pending action. Slot-only updates validate all indices and lore types and prepare every stack before writing changed slots. The new action request takes effect after the writes succeed. A close event from the player or a foreign replacement retires the owning session. Navigation disposes the old handle before opening the next view.

The reference profile shares the Showcase Itemel keyframes and keeps an interval for live statistics. The equipment page refreshes on its equipment watch. Named tracks and tweens can update slots while the handle owns the menu. Run `/vieweltest container` to open it. The server offers the journal pack and can open the plain chest after a decline.

[Container profile on the Korean 26.4 client](screenshots/container-profile-ko.jpg)
