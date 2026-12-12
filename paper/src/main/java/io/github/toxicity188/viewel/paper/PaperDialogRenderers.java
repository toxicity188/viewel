/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.view.ViewContent;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.*;
import java.util.function.Predicate;

final class PaperDialogRenderers {
    private PaperDialogRenderers() {
    }

    static final Renderer<Player, ItemStack> NATIVE = request -> dialog(request, nativeBody(request.content()), null, null);

    private static Renderer.Handle dialog(
        Renderer.Request<Player, ItemStack> request,
        List<DialogBody> body,
        @Nullable PaperCanvas style,
        @Nullable CanvasLayout layout
    ) {
        var content = request.content();
        var buttons = new ArrayList<ActionButton>();
        for (int index = 0; index < content.buttons().size(); index++) {
            var button = content.buttons().get(index);
            int action = index;
            var faces = layout == null ? List.<CanvasLayout.Action>of() : layout.elements().stream()
                .filter(CanvasLayout.Action.class::isInstance).map(CanvasLayout.Action.class::cast)
                .filter(face -> face.buttonIndex() == action).toList();
            Predicate<Context> guard = faces.isEmpty() ? null : current -> faces.stream().anyMatch(face -> face.active(current));
            var callback = guard != null && !guard.test(request.displayed()) ? null : DialogAction.customClick((response, audience) -> {
                if (audience instanceof Player actor) {
                    var fields = button.readsInputs() ? submitted(content.inputs(), response) : Map.<String, Object>of();
                    request.submit().accept(actor, action, fields, guard);
                }
            }, callbackOptions());
            var label = button.label();
            if (style != null && style.sprite() instanceof PaperCanvas.SpriteCatalog sprites) {
                label = sprites.formButton(label);
            }
            buttons.add(ActionButton.create(label, button.tooltip(), button.width(), callback));
        }
        var base = base(content, layout)
            .inputs(content.inputs().stream().map(input -> nativeInput(input, request.drafts().get(input.id()))).toList())
            .body(body).build();
        var type = switch (content.layout().kind()) {
            case AUTO -> buttons.isEmpty() ? DialogType.notice() : DialogType.multiAction(buttons, null, content.layout().columns());
            case MULTI_ACTION -> DialogType.multiAction(buttons, null, content.layout().columns());
            case NOTICE -> buttons.isEmpty() ? DialogType.notice() : DialogType.notice(buttons.getFirst());
            case CONFIRMATION -> DialogType.confirmation(buttons.getFirst(), buttons.getLast());
        };
        request.player().showDialog(Dialog.create(factory -> factory.empty().base(base).type(type)));
        return Renderer.Handle.NONE;
    }

    record Canvas(
        Presentation.Canvas<Player> settings,
        @Nullable PaperCanvas style
    ) implements Renderer<Player, ItemStack> {
        Canvas {
            if (style != null && !style.theme().equals(settings.layout().theme())) {
                throw new IllegalArgumentException("Unknown Canvas theme: " + settings.layout().theme());
            }
        }

        @Override
        public boolean available(Player player, ViewContent<Player, ItemStack> content) {
            return style != null && style.applied().test(player);
        }

        @Override
        public Handle present(Request<Player, ItemStack> request) {
            var layout = settings.layout();
            var canvas = Objects.requireNonNull(style, "Canvas renderer has no configured style");
            var body = canvas.paint(layout, request.content(), request.displayed(), index ->
                ClickEvent.callback(audience -> {
                    if (audience instanceof Player actor) {
                        request.submit().accept(actor, index, Map.of(), layout.elements().isEmpty() ? null :
                            current -> layout.elements().stream().anyMatch(element ->
                                element instanceof CanvasLayout.Action action && action.buttonIndex() == index && action.active(current)));
                    }
                }, callbackOptions()), key -> settings.captions().get(key).build(request.player(), request.displayed()));
            if (!request.content().inputs().isEmpty()) return dialog(request, body, canvas, layout);
            var base = base(request.content(), layout).body(body).build();
            var type = request.content().layout().escape()
                ? DialogType.dialogList(RegistrySet.keySet(RegistryKey.DIALOG, List.of()), null, 1, 150)
                : DialogType.notice();
            request.player().showDialog(Dialog.create(factory -> factory.empty().base(base).type(type)));
            return Handle.NONE;
        }
    }

    private static DialogBase.Builder base(ViewContent<Player, ItemStack> content, @Nullable CanvasLayout layout) {
        var base = DialogBase.builder(layout == null || layout.showTitle() ? content.title() : Component.empty())
            .pause(content.layout().pause()).canCloseWithEscape(content.layout().escape());
        if (layout != null) {
            base.externalTitle(content.title());
            if (content.inputs().isEmpty() && content.layout().escape()) base.afterAction(DialogBase.DialogAfterAction.NONE);
        }
        return base;
    }

    private static Map<String, Object> submitted(List<ViewContent.Input> inputs, DialogResponseView response) {
        var fields = new HashMap<String, Object>();
        for (var input : inputs) {
            var id = input.id();
            fields.put(id, switch (input) {
                case ViewContent.TextInput ignored -> response.getText(id);
                case ViewContent.ChoiceInput ignored -> response.getText(id);
                case ViewContent.NumberInput ignored -> response.getFloat(id);
                case ViewContent.BooleanInput ignored -> response.getBoolean(id);
            });
        }
        return fields;
    }

    private static ClickCallback.Options callbackOptions() {
        return ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();
    }

    private static List<DialogBody> nativeBody(ViewContent<Player, ItemStack> content) {
        return content.body().stream().map(body -> switch (body) {
            case ViewContent.Text<ItemStack> text -> (DialogBody) DialogBody.plainMessage(text.component());
            case ViewContent.Item<ItemStack> item -> {
                if (item.value().isEmpty()) throw new IllegalArgumentException("Empty item body");
                yield DialogBody.item(item.value().clone()).build();
            }
        }).toList();
    }

    private static DialogInput nativeInput(ViewContent.Input input, Object draft) {
        boolean restored = input.accepts(draft);
        return switch (input) {
            case ViewContent.TextInput t -> DialogInput.text(t.id(), t.label()).maxLength(t.maxLength())
                .initial(restored ? (String) draft : t.initial()).build();
            case ViewContent.BooleanInput b -> DialogInput.bool(b.id(), b.label(), restored ? (boolean) draft : b.initial(), "true", "false");
            case ViewContent.NumberInput n -> DialogInput.numberRange(n.id(), 200, n.label(), "options.generic_value",
                n.min(), n.max(), restored ? (float) draft : n.initial(), n.step());
            case ViewContent.ChoiceInput c -> DialogInput.singleOption(c.id(), 200, c.choices().entrySet().stream()
                .map(e -> SingleOptionDialogInput.OptionEntry.create(
                    e.getKey(), e.getValue(), e.getKey().equals(restored ? draft : c.initial()))).toList(), c.label(), true);
        };
    }
}
