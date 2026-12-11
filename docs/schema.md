# View bundles and providers

A view defines a title, body, inputs, and actions. A Java `ViewBuilder<P, I>` builds a reusable template. A YAML `ViewBundle` groups named views, fragments, and button presets. Both paths resolve to the same logical content and session actions.

## Bind and load a bundle

Use `ViewelGaml.registerDefinitions(new GamlBuilder()).create()` as in [Getting started](getting-started.md). The binding recognizes `config-version: 1` and rejects unknown declaration fields. Register providers and callbacks before creating the engine, then call `engine.reload(bundle)`. If a candidate fails to compile, the previous registry stays available. Open sessions keep their original registry, including navigation targets.

For a single declaration, bind `ViewDefinition` and call `engine.parse(definition)`. To deserialize directly to a compiled template, use `ViewelGaml.registerTemplates` with `engine::parse` and the exact `TypeToken<ViewTemplate<Player, ItemStack>>`. Keep opaque provider configuration in the provider's own schema. YAML serialization preserves declaration data, while formatting and comments can change.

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

## Reuse and filter content

- Define body fragments under `fragments` and insert them with an `include` body. Cycles, depth above 32, and expansion beyond 1,024 body elements fail.
- Define reusable button labels and actions under `button-presets`. Built-in presets include `back`, `close`, `refresh`, `next-page`, and `previous-page`.
- Filter body entries and buttons with `visible-when`. For example, compare a context key with `equals: true`. An action is also checked against current context when dispatched.
- Use a `repeat` body to read a List from context. Each iteration exposes `item` and a zero-based `index`. Use one paginated repeat per view if you add page buttons. See the `list` view in the reference bundle.
