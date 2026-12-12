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

For plugin data outside Viewel state, tell the engine when a watched value changes. For example, declare `refresh: {policy: on-change, watch: [equipment]}` and call `engine.invalidate(player, "equipment")` from your equipment integration. Viewel coalesces invalidations.

## Automatic presentation

The default `owned-only` allows automatic updates on verified screens such as the read-only chest. Native and Canvas evaluate changes but wait for an action or host refresh. To allow full Dialog sends on one input-free view, add this setting to its declaration.

```yaml
refresh:
  policy: on-change
  safety: allow-reopen
  min-interval-ticks: 5
```

In Java, use `new RefreshPolicy(RefreshPolicy.Mode.ON_CHANGE, Set.of(), 5, RefreshSafety.ALLOW_REOPEN)`. Both Viewel types live in the `session` package. The three-argument constructor and version 1 YAML without `safety` retain `OWNED_ONLY`.

The existing five-tick owner task checks the configured interval, watches, animation playback and displayed revision. Unchanged content and context keep their callbacks. A completed tween can send its final sample. Automatic sends skip forms, active editors, external input and busy handles. Extension renderers still need verified ownership.

**Dialogs have no reliable close or current-screen signal.** Escape and foreign replacement can go unnoticed. Until the logical session ends, another send can reopen the Dialog, cover another UI, or reset scroll and focus. Use the default if this is unacceptable. End the session when the host knows the interaction has ended.

## Session close callbacks

Register on the active owner thread. Keep the returned `CloseRegistration` and call `close()` to cancel it after delivery. Cancellation is idempotent and thread-safe. Each registration still pending when termination starts runs once, after the session and its submissions are invalidated. One callback failure does not prevent the others from running.

```java
var fallback = session.onClose(close ->
    logger.info("Pending result for " + close.sessionId() + " ended with " + close.reason()));
```

`CloseContext.state()` is a shallow snapshot of the last committed shared state. It excludes locals, drafts and render-only values. Keep values immutable. The callback can run synchronously on the entity owner, a scheduler retirement thread or the thread closing the engine. Do not block, access Bukkit objects, capture the player or navigate. Queue immutable data for further processing. Owner-only renderer disposal and `ViewLifecycle` hooks can be unavailable after retirement.

Explicit close, death, disconnect, session replacement, timeout, failed presentation replacement, verified screen loss, scheduler retirement and shutdown end a session. Push, Back, frame replacement and internal redraws do not. Inventory events distinguish `SCREEN_CLOSED` from `SCREEN_REPLACED` when possible. An ownership check alone yields `SCREEN_LOST`. Closing an Anvil to submit or return to its parent is an internal transition.

For results shown through Viewel, `session.onClose(callback, presented)` unregisters automatically when a successful send matches the pure displayed-context predicate. Rendering alone cannot disarm the fallback. A successful server send does not confirm client receipt. See [equipment enhancement](animation.md#equipment-enhancement).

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
