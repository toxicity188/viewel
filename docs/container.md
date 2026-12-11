# Chest containers

Use `renderer: container` for a read-only chest that displays a view's text or items. Start with the [Container and Anvil bundle](renderers.md#container-and-anvil). Items come from normal providers and are cloned before presentation. Text entries become named paper items. Optional lore uses a rendered text body entry.

Map unique, zero-based top slots in `renderer-options.slots`. Supply `slot` and `body`, and optionally `lore` and `button`. Keep references valid after visibility, repeats, and pagination resolve. The renderer prepares every projected stack before applying slot changes. A missing or out-of-range projection rejects the candidate.

The menu blocks inventory transfers, hotbar moves, and drags. A mapped top-slot left or right click queues the action for the next owner-thread turn. The renderer defers refresh during this interaction and checks that the same menu and request still own the click. Closing the owned menu retires its session.

An optional `background` names a title glyph in the installed Canvas style. The title uses it when the matching pack revision is applied. Changed title content or decoration can require reopening the menu. Slot-only updates can keep the same menu, including playback updates.

Try `/vieweltest container` in the reference plugin. The chest displays equipment, a sampled Itemel animation, and an action that opens the Anvil editor. [Actual Korean client capture](screenshots/container-profile-ko.jpg)
