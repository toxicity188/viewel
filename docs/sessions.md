# Sessions, actions, and forms

Open a registered view with `engine.open(player, "profile")`. The returned `ViewSession<Player>` represents one logical interaction. Opening another view directly for the same player replaces that session. Use navigation to keep state and history together.

## State and navigation

Use `session.state()` for values shared across frames and `session.locals()` for values belonging to the current frame. Use a `StateKey<T>` with a stable name and reference type. `get` returns an Optional. Store immutable values where possible. Equal writes do not invalidate the view, and context snapshots are shallow.

`push(target, arguments)` opens a child with explicit local arguments. `replace(target, arguments)` replaces the current frame. `back()` restores the parent's locals and accepted drafts, while retaining current shared state. At the root, Back leaves the root in place. The stack is limited to 32 frames. Close, disconnect, timeout, and engine shutdown retire session callbacks.

A `ComputedState.Value<T>` declares its output type and the context keys it reads. Viewel orders computations by dependency and rejects cycles when building the engine. Computed values go into render context. Keep computations cheap and free of side effects.

Add these registrations to the starter plugin before creating the engine. The example keeps the name across views and computes a greeting used by the profile.

```java
var nickname = new StateKey<>("nickname", String.class);
builder.computed(new ComputedState.Value<>(new StateKey<>("greeting", String.class), List.of("nickname"),
    context -> "Hello, " + Objects.requireNonNullElse(context.get("nickname", String.class), "player")));
builder.callback("example:save", action -> {
    var name = action.inputs().get("nickname", String.class).orElseThrow();
    action.session().state().set(nickname, name);
    action.session().back();
});
```

The snippet uses `java.util.List`, `java.util.Objects`, and Viewel's `state.StateKey` and `state.ComputedState`. The test plugin computes page boundaries and animation controls with the same API.

For plugin data outside Viewel state, tell the engine when a watched value changes. For example, declare `refresh: {policy: on-change, watch: [equipment]}` and call `engine.invalidate(player, "equipment")` from your equipment integration. Viewel coalesces invalidations. Owned presenters can refresh visible content under their policy. Native and Canvas require an explicit presentation to show the new state.

## Open and submit a form

```yaml
config-version: 1
views:
  profile:
    title: Profile
    body:
      - {type: text, text: '[context:greeting]'}
    buttons:
      - {label: Edit name, action: {type: push, target: rename}}
      - {preset: close}
  rename:
    title: Edit name
    layout: {type: confirmation}
    inputs:
      - {type: text, id: nickname, label: Name, initial: {context: nickname}, max-length: 16}
    buttons:
      - label: Save
        action: {type: submit, action: {type: callback, id: 'example:save'}}
      - {preset: back, label: Cancel}
```

Native and Canvas forms support `text`, `boolean`, `single-option`, and `number-range`. Use stable input IDs. Choice options map valid keys to display labels. Viewel validates declared fields before invoking a submit action. Cancel ignores the draft. Treat accepted text as literal content and check domain-specific constraints before committing it.

A Java button accepts an `ActionIntent` and a `ViewAction<P>` lambda, as in the starter plugin. A YAML button can invoke a named callback or a built-in action such as `push`, `replace`, `back`, `close`, `refresh`, `set-state`, or `sequence`. Register custom YAML action types with `actionProvider`. A sequence runs in order and stops after navigation retires its revision. Earlier external effects remain applied.

Use `action.displayed()` for the displayed context, `action.inputs()` for the validated submission, and `action.session().state()` for current state. Check permissions and current game data in callbacks that change the game. The framework checks actor and revision, rejects repeated or stale submissions, and checks action guards against current context.

For external forms, `session.requestInput(provider, request, receive)` suspends the frame. Use `InputProvider<P, T>` to deliver a typed result, cancellation, or failure.

## Present asynchronous data

Start I/O on a worker with immutable request data. Pass your `CompletionStage` to `session.load` on the player owner thread. Viewel calls the receiver with Loading immediately and later delivers Ready or Error on the owner thread. A newer load or navigation discards stale delivery. The stage and executor remain yours to manage.

This method takes a stage that a repository has already started. A view can read `status` from its render context. Call it again with a fresh stage to retry.

```java
static void showStatus(ViewSession<Player> session, CompletionStage<String> operation) {
    var status = new StateKey<>("status", String.class);
    session.load(operation, result -> session.locals().set(status, switch (result) {
        case LoadResult.Loading<String>() -> "Loading...";
        case LoadResult.Ready<String>(var value) -> value;
        case LoadResult.Error<String>(var error) -> "Couldn't load data. Try again.";
    }));
}
```

Import `session.ViewSession` and `state.LoadResult` from Viewel and `java.util.concurrent.CompletionStage`. Keep Bukkit player, inventory, and world access on their owning thread. For Native and Canvas, add a Refresh button so a player can display the latest result without unsolicited screen replacement. Try the reference plugin's `async` view for success, failure, and retry.
