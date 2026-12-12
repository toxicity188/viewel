# Pre-release API migration

The [historical migration notes](history/api-migration.md) describe changes between development versions. For Viewel 1.0.0, start with the [user guide](README.md).

## Engine composition

The original three-argument Paper builder, individual provider methods, `create()` and `reload(bundle)` remain available. For a host that owns its declaration binder, use the [injection example](schema.md#inject-providers-and-templates). The standard binder applies strict unknown-field checks to renderer option records as well.

| Previous usage | Migration |
| --- | --- |
| `builder.create()` followed by the first `engine.reload(bundle)` | Use `builder.create(bundle)` to compile before listener registration. This includes Java views from the builder and rejects duplicate IDs. |
| `engine.registry().get(id)` captured during startup | Keep the captured template for fixed content or inject `engine.reference(id)` for a fresh lookup on each `get()`. |
| Custom implementation of `Viewel<P, I>` | Implement `gaml()` to expose the declaration binder. |
| Three-component record pattern for `ViewCompileContext` | Match `(gaml, lexel, itemel, providerId)`. The original three-argument constructor still works. |

## Java declaration shortcuts

The following additions preserve the original constructors, renderer SPI and version 1 YAML.

```java
var level = StateKey.integer("level");
var progress = AnimationKey.decimal("forge").valueKey();
var label = ComputedState.of(
    StateKey.string("label"),
    context -> String.valueOf(context.get(level.name())),
    level.name()
);
```

Register the declaration with the engine's `computed` method. Use `progress.name()` as a dependency for a computation that needs the sampled tween. For domain values use `StateKey.of(name, type)` or `AnimationKey.of(name, type)`.

```java
var view = new ViewBuilder<Player, ItemStack>(lexel.parse("Journal"))
    .text(Component.text("Display name"))
    .itemSnapshot(icon, ItemStack::clone)
    .input(new ViewContent.TextInput("name", Component.text("Name"), "", 16))
    .button(Component.text("Save"), action -> save(action.inputs()))
    .button(Component.text("Cancel"), ActionIntent.CANCEL, action -> action.session().back())
    .build();
```

Supply your own `save` callback. A fixed item is copied on registration and on every render. For dynamic content use the existing template overloads. To customize rendered content, use `frame.withTitle(title).editBody(body -> body.set(0, replacement))`. The list is detached. Unchanged elements, including mutable items, are shared. Replace a mutable element before changing it.
