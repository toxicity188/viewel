# View bundles and providers

A view defines a title, body, inputs, and actions. A Java `ViewBuilder<P, I>` builds a reusable template. A YAML `ViewBundle` groups named views, fragments, and button presets. Both paths resolve to the same logical content and session actions.

## Bind and load a bundle

Use `builder.gaml()` as in [Getting started](getting-started.md). The standard binder recognizes `config-version: 1` and rejects unknown declaration fields. Reading a `ViewBundle` or `ViewDefinition` produces source data without running providers. Keep source data for serialization. Formatting and comments can change.

`builder.create(bundle)` compiles declarations and resolves navigation against the bundle and any Java templates registered with `view`. Duplicate IDs fail. Paper registers listeners only after compilation succeeds and removes its own listeners if registration fails. The original `create()` starts with just the registered templates. Call `engine.close()` at shutdown or if later application initialization fails. The host retains ownership of injected objects.

## Inject providers and templates

Create the declaration binder, Lexel, Itemel and extension objects first. Use the same Lexel instance to create Itemel. `ViewelGaml.builder()` installs strict Viewel, Lexel and Itemel source adapters. If you assemble your own Gaml builder, call each library's `registerDefinitions` before adding custom overrides. An injected Gaml is used as supplied.

```java
record Greeting(String prefix) {}

var gaml = ViewelGaml.builder().create();
var bundle = Objects.requireNonNull(gaml.fromYaml(reader, ViewBundle.class));
var builder = PaperViewel.builder(plugin, gaml, lexel, itemel);
ViewelBuilder<Player, ItemStack> registrations = builder;
registrations.textProviders(textProviders)
    .itemProviders(itemProviders)
    .actionProviders(actionProviders)
    .renderers(renderers)
    .callbacks(callbacks)
    .textProvider("app:greeting", Greeting.class, greeting ->
        (player, context) -> Component.text(greeting.prefix() + player.getName()));
var engine = builder.create(bundle);
```

Each map uses namespaced IDs and existing instances of `TextProvider`, `ItemProvider`, `ActionProvider`, `RendererProvider` or `ViewAction`. Registration copies entries and retains the objects. The common builder also accepts `views` for compiled Java templates. Keep the Paper builder for `canvas` and Paper-specific return types.

For example, `title: {type: 'app:greeting', prefix: 'Welcome '}` binds a `Greeting` once per compilation. The typed overloads of `textProvider`, `itemProvider`, `actionProvider` and `renderer` take a class or an exact Gaml `TypeToken<T>` for generic options. Renderer options come from `renderer-options`. The other providers receive the payload after dispatch removes `type`. The compiler returns a reusable template, action or renderer. Read player data only during execution. Callbacks receive the current session through their action context.

After creation, inject the engine or a template into application services. A nested configuration can contain inline views, Lexel components and Itemel items.

```java
record Menu(List<ViewTemplate<Player, ItemStack>> pages, ComponentTemplate<Player> caption) {}

var runtime = engine.templateGaml();
var menu = Objects.requireNonNull(runtime.fromYaml("""
    pages:
      - title: {type: app:greeting, prefix: 'Hi '}
    caption: Profile
    """, Menu.class));
var fixed = menu.pages().getFirst();
var latest = engine.reference("profile");
```

Reuse this runtime binder for the engine's lifetime. It derives from the supplied Gaml settings and registers the exact Paper template types. To install only the Viewel adapter, use `ViewelGaml.registerTemplates(gaml.newBuilder(), engine, new TypeToken<ViewTemplate<Player, ItemStack>>() {}).create()`. The original `engine::parse` overload remains available. Inline views use `engine.parse` and must be self-contained. Use a bundle for fragments, custom presets and cross-view validation.

- `engine.open(player, fixed)` keeps the supplied template. Named navigation uses the registry pinned when that session opens.
- `latest.get()` reads the current immutable registry each time and throws `IllegalArgumentException` if the ID is absent. A previously returned template stays fixed.
- `engine.open(player, "profile")` resolves the name and pins navigation to the same registry, even during a concurrent reload.
- `engine.reload(bundle)` replaces the entire registry, including initial Java entries. A failed reload keeps the previous registry. Active sessions retain their original views and navigation targets.

See the [independent consumer](../verification/consumer/src/test/java/InjectionConsumerTest.java) for a runnable example.

## Display localized text and items

Scalar text goes to Lexel. So does a mapping with `value` and `lang`. Lexel resolves MiniMessage, locale variants, and expressions such as `[context:item]`. Use `type: literal` to display plain text. An item mapping goes to Itemel by default. Use explicit `type: lexel` or `type: itemel` to select the same providers by name.

Register the following providers on the Paper builder from the starter plugin, before `create()`.

```java
builder.textProvider("example:name", payload ->
    (player, context) -> Component.text(player.getName()));
builder.itemProvider("example:held", payload -> (player, context) -> {
    var item = player.getInventory().getItemInMainHand();
    return item.isEmpty() ? new ItemStack(Material.PAPER) : item;
});
```

The first lambda runs at compilation and receives the detached provider payload without its dispatch `type`. The returned template reads the player and render context on the owning thread. These two providers take no options. For an option-bearing provider, validate the payload while compiling it. The two-argument provider overload also receives `ViewCompileContext`, which can bind that payload to a record. Prefer namespaced IDs such as `example:held`.

Save this bundle as `profile.yml`. Import `org.bukkit.Material` for the placeholder. The native item body requires a nonempty stack, so the provider returns paper when the player's hand is empty. The journal also uses a placeholder to keep empty equipment slots visible.

```yaml
config-version: 1
fragments:
  heading:
    body:
      - {type: text, text: {type: 'example:name'}}
views:
  profile:
    title:
      value: '<gold>Equipment'
      lang: {ko: {value: '<gold>장비'}}
    body:
      - {type: include, fragment: heading}
      - {type: item, item: {type: 'example:held'}}
      - {type: item, item: {material: 'minecraft:diamond'}}
    buttons:
      - {preset: refresh}
      - {preset: close}
```

In Java, you can pass component and item templates directly to `ViewBuilder`. The reference plugin's [provider registrations](../test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ViewelTest.java) include live attributes, six equipment slots, and localized labels. Its [bundle](../test-plugin/src/main/resources/profile.yml) contains their payloads.

## Refresh a view

Set `refresh.policy` to `manual`, `on-change` (default), `on-action`, or `interval`. An empty `watch` matches every key. The minimum `min-interval-ticks` is five. Set `refresh.safety` to `owned-only` (default) or `allow-reopen`. Read the [Dialog safety limits](sessions.md#automatic-presentation) before enabling automatic sends.

## Reuse and filter content

- Define body fragments under `fragments` and insert them with an `include` body. Cycles, depth above 32, and expansion beyond 1,024 body elements fail.
- Define reusable button labels and actions under `button-presets`. Built-in presets include `back`, `close`, `refresh`, `next-page`, and `previous-page`.
- Filter body entries and buttons with `visible-when`. For example, compare a context key with `equals: true`. An action is also checked against current context when dispatched.
- Use a `repeat` body to read a List from context. Each iteration exposes `item` and a zero-based `index`. Use one paginated repeat per view if you add page buttons. See the `list` view in the reference bundle.
