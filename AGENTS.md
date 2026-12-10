# Viewel — implementation specification and agent instructions

## 1. Purpose and scope

Viewel is a declarative, stateful, reactive Minecraft UI library built on gaml, Lexel and Itemel. It compiles YAML or Java declarations into reusable view templates and opens player-specific sessions. It owns navigation, state, rendering orchestration, input, actions, scheduling and lifecycle; it does not duplicate text, item or YAML engines.

Project: `viewel`; group and base package: `io.github.toxicity188.viewel`; initial version `1.0.0`; MIT license. Primary target: Minecraft/Paper 26.4. Only `api`, `paper`, and non-published `test-plugin` subprojects. The library has no plugin descriptor, automatic bootstrap or standalone plugin lifecycle; the consumer initializes it with its Plugin and closes it on disable. No Fabric, Velocity, inventory GUI renderer, resource-pack generator, pixel layout engine or client mod in this release. A native Dialog is the primary renderer, not an arbitrary HTML-like canvas.

Communicate and report in Korean; code, identifiers, Javadoc, README and docs in English. Read repository instructions and existing code first, preserve user edits and conventions, implement the smallest cohesive solution, and verify actual released APIs before coding. Never modify upstream repositories, commit, push, release or publish remotely without explicit authorization.

## 2. References and build
Inspect actual release artifacts, sources and API contracts, not just development branches:

- gaml: https://github.com/toxicity188/gaml — YAML tree, adapters, configuration updates and safe persistence.
- Lexel: https://github.com/toxicity188/lexel — `Lexel`, `Context`, `ComponentTemplate`, localized definitions, dictionary, text Molang and gaml adapter.
- Itemel: https://github.com/toxicity188/itemel — `Itemel<P,I>`, `ItemTemplate<P,I>`, declarations, item ownership and gaml binding.
- Paper: https://github.com/PaperMC/Paper ; https://docs.papermc.io/paper/dev/dialogs/ ; https://jd.papermc.io/paper/26.4/ — Dialog, response, custom click, audience and scheduler APIs.
- Adventure: https://github.com/PaperMC/adventure — Components, click/hover events, sound and audience.
- Dialog Engine: https://github.com/resourcepack-ai/dialog-engine — declarative dialogs, action and session examples.
- KaMenu: https://github.com/Katacr/KaMenu — navigation, timeout and dialog task ownership.
- okaeri-menu: https://github.com/OkaeriPoland/okaeri-menu — reactive data, loading/error states and refresh tests.
- Glyphwork: https://github.com/flyingfinger1/Glyphwork — reference for future advanced UI; do not copy its resource-pack renderer.
- AnvilGUI: https://github.com/WesJD/AnvilGUI — optional anvil input; check actual 26.4 and mapping support before use. The previously inspected tree had only `26_R1` and documented Spigot mapping requirements; do not infer compatibility from that.
- run-task: https://github.com/jpenilla/run-task ; resource-factory: https://github.com/jpenilla/resource-factory — test plugin tooling.

Gradle Kotlin DSL, wrapper, version catalog `gradle/libs.versions.toml` and `buildSrc` precompiled convention plugins. Pin resolved releases/builds where practical; identify snapshots and alpha dependencies honestly. JDK 25 toolchain; aim for Java 21 API bytecode and the lowest feasible Paper module bytecode, but do not claim Java 21 runtime compatibility if dependency variants or linkage require 25. Paper 26.4 is mandatory; assess earlier Dialog-capable Paper versions (including 26.3 and 1.21.7+ where feasible), verify actual host Adventure and Lexel/Itemel compatibility. No claim of support before native validation. No Spigot or Folia support claim without evidence.

`api` exposes necessary gaml, Lexel, Itemel and Adventure types, not Paper classes. `paper` depends on api, uses Paper as host-provided, implements native rendering and lifecycle. `test-plugin` consumes public APIs and is not published. Use Vanniktech Maven Publish for `viewel-api` and `viewel-paper`, sources/Javadoc JARs, license/third-party notices and accurate POM/module metadata. No relocation of shared public API types. If optional AnvilGUI is proven compatible and embedded, isolate/relocate only its private implementation, preserve reflection classes, notices and mapping requirements; never minimize blindly. Verify independent artifact consumers using both metadata and POM. Keep shared convention plugins small and module scripts specific.

## 3. Public API and compilation model

Use coherent Java APIs callable from Kotlin. The following are target contracts, not permission to invent unavailable upstream methods. Adjust signatures minimally if actual APIs require it and document changes.

```java
interface Viewel<P,I> extends AutoCloseable {
    ViewTemplate<P,I> parse(ViewDefinition definition);
    ViewRegistry<P,I> registry();
    ViewSession<P> open(P player, String id, Context context);
    Optional<ViewSession<P>> session(P player);
    void invalidate(P player, String key);
    void close(P player);
    Lexel<P> lexel();
    Itemel<P,I> itemel();
    void close();
}
interface ViewTemplate<P,I> {
    ViewContent<I> render(P player, Context context);
}
```

Provide convenient empty-context overloads, Java ViewBuilder, ButtonBuilder, and engine builder; support opening registered and directly supplied compiled views through the same lifecycle. `PaperViewel.builder(plugin, lexel, itemel)` accepts existing engines, never silently creates replacements; validate that Itemel uses the supplied Lexel or document an explicit alternative contract. Public API must distinguish pure render from stateful presentation. ViewContent is logical, detached rendered data; no Bukkit Dialog in api. Use typed records/sealed types where useful, not an elaborate virtual DOM. Mutable platform items must be owned/copied; never expose cached mutable item instances. Immutable Component values can be reused. Callback templates must not have hidden side effects during rendering. Non-null contracts, shallow/deep ownership, thread restrictions, exceptions and lifecycle documented.

YAML and declarative Java builders converge on one compiler. Definitions preserve detached gaml tree nodes with defensive copies. Compile provider dispatch, text and item templates, predicates, action plans, fragments and animation frames once. Resolve registry references and validate all branches before publishing a registry; no repeated YAML parsing in render. Registries are immutable snapshots; duplicate keys and unknown IDs fail with definition/path/provider diagnostics. Existing sessions pin the registry and engine references used to create them. Reload validates a complete candidate before atomic swap for new sessions; existing sessions retain old definitions by default. No implicit migration of open sessions. Failed reload retains the old registry; no partial publication or destructive save on validation failure.

## 4. Providers and registries

Text and items are not hard-wired to one engine. Use the existing template contracts:

```java
interface TextProvider<P,I> {
    ComponentTemplate<P> compile(YamlElement definition, ViewCompileContext<P,I> context);
}
interface ItemProvider<P,I> {
    ItemTemplate<P,I> compile(YamlElement definition, ViewCompileContext<P,I> context);
}
interface ActionProvider<P,I> {
    ActionTemplate<P> compile(YamlElement definition, ViewCompileContext<P,I> context);
}
```

ViewCompileContext supplies the existing Lexel/Itemel and contextual path, and bounded compiler services where needed. Avoid exposing mutable engine globals. Builder registers text, item, action, callbacks, views, fragments, button presets, state providers, input providers and animation extensions as needed; do not force a separate generic registry abstraction for every map. Use stable namespaced IDs for external extensions and reserve built-ins. Reject duplicates and unknown types; no reflective class loading from YAML.

Default text: scalar string or Lexel `ComponentDefinition` (value/lang). Explicit `type: lexel` strips only the dispatch field before passing the remaining node to LexelGaml. `type: literal` inserts plain text, not MiniMessage. Default item: Itemel definition; explicit `type: itemel` strips dispatch field and uses ItemelGaml/Itemel compiler. The `type` of a Body is separate from `type` of its nested text/item provider. External providers receive detached provider-specific payload, with dispatch field removed consistently; validate unknown fields in the provider, not a universal schema. Example:

```yaml
title:
  type: example:translation
  key: profile.title
body:
  - type: text
    text: '<gold>[context:name]'
  - type: item
    item: {type: example:equipment, slot: main-hand}
  - type: item
    item: {type: itemel, material: 'minecraft:diamond'}
```

Allow direct code-supplied ComponentTemplate and ItemTemplate. Do not reserialize external text to MiniMessage or external items to YAML/NBT merely to render. Clone borrowed items at the Paper presentation boundary; reject null/empty results unless a specifically documented optional body is used. Missing optional integration must report provider ID and cause when requested; independent providers continue working. No hard dependencies on Nexo, ItemsAdder, Oraxen or RPG plugins. Provide example custom translation and equipment providers. All providers use the same player and render Context. External dependencies are declared with watch keys/invalidation, not inferred by parsing Lexel source.

## 5. Session, state, navigation and lifecycle

One logical active Viewel session per player per engine. Unique session ID and monotonically increasing frame/presentation generations. Track stable player identity (UUID in Paper) and avoid retaining disconnected players indefinitely. `isActive()` means server-side logical activity, not proof of client screen visibility. Separate session state from current screen ownership and presentation capability.

Scopes and precedence (lowest to highest): engine global defaults, session state initialized from open Context, current frame arguments/local state, computed/render values. Input values are separate until explicitly committed; never automatically override server-owned values. Reserve internal keys, reject incompatible types/collisions as documented. Parent frame locals are not implicitly merged across every level: push carries shared session state and explicit child arguments; back restores saved parent locals with current shared values. If inherited locals are offered, require explicit copy semantics. Context is a fresh shallow snapshot per render; values must be immutable or defensively copied by their owners. Do not mutate Lexel Context or retain mutable render maps in callbacks.

Provide typed `StateKey<T>` (name/type), `ViewState.get/set/remove/update/batch/snapshot`, explicit type checks and absent-value semantics; no null values unless specifically modeled. Distinguish missing from wrong type. Batch multiple writes, coalesce invalidation once, define failure behavior (prefer all-or-nothing for in-memory changes). Equality-based no-op writes do not mark dirty; mutable values require explicit invalidation. Scope access is explicit for session vs frame. Computed values use declared dependency keys, deterministic topological evaluation, cycle detection, and transitive invalidation. Evaluate each needed computed/provider value at most once per render; guard recursive evaluation. Do not run side-effectful providers during compile. Async loaders are explicit and bounded, with Loading/Ready/Error results, cancellation or stale-completion rejection, and retry hooks. Capture immutable identifiers/data before dispatch; do not access Bukkit objects off platform thread. Apply results on owner thread only if session/frame/request generation still valid. Session-scoped loaders may survive navigation only when explicitly scoped; frame-scoped work is cancelled/suspended on navigation.

`open` creates new session and retires prior session; `push` saves current frame and opens child; `replace` replaces top frame; `back` restores previous frame (root policy explicit, default no-op or close documented); `refresh` requests rerender without changing navigation; `close` idempotently ends logical session. Explicit overloads carry Context. Limit depth (default 32), frame/element expansion, pending operations, callbacks and session lifetime. Failed navigation compiles/renders candidate before committing stack; on send failure retire or roll back deterministically, never leave an inconsistent active callback. Frame locals and submitted draft state persist on back; unsubmitted native input and scroll position cannot be promised to persist.

Lifecycle hooks Open, Suspend, Resume, Close with reason; exactly-once close, no hook recursion or double execution; retire generation before invoking external hooks. Session states CREATED, ACTIVE, SUSPENDED, CLOSING, CLOSED. Input provider suspension is distinct from frame push. Quit, kick, plugin disable, explicit close, confirmed external replacement/close and timeout clean resources. Engine close unregisters only owned listeners, cancels tasks, invalidates callbacks, releases sessions and owned executors, never shuts down consumer-owned executors. No late async result, timer or stale callback can close/reopen a replacement session. Do not blindly close a foreign client screen.

## 6. Reactive rendering and native Dialog safety (critical)

First implement a native Paper 26.4 compatibility probe using released API and a real client where available. Check actual Dialog types, `showDialog`/close behavior, `DialogResponseView`, callback lifetime and uses, `afterAction`, input preservation, escape closure, foreign screen replacement, and whether any supported API establishes current client screen ownership or partial updates. Inspect source if necessary. Record results; do not infer visibility from a server-side map, a successful send, `canCloseWithEscape(false)`, or timeout alone. No direct NMS/packet interception or speculative protocol layer in v1. Native Dialog support begins only on versions with a verified usable API; no fake inventory fallback.

Server state updates and client presentation are separate operations. Provide MANUAL, ON_CHANGE, ON_ACTION, INTERVAL policies plus explicit `refresh` and `invalidate(player,key)`. Declare watch keys at view/element/provider level; unknown dependency tracking conservatively invalidates the view rather than inventing Lexel AST inspection. Coalesce same-tick invalidations, use bounded minimum transmission interval (suggest 5 ticks), compare rendered semantic content before sending, exclude freshly generated callback tokens from equality, include action/arguments/visibility changes that affect behavior. Use one bounded scheduler/dirty queue per engine or equivalent measured design; no per-element repeating task. No busy polling all online players. Schedule on Paper owner thread; distinguish Folia support if absent.

**Default presentation safety:** when no reliable screen ownership/closure signal exists, unsolicited automatic re-show is disabled. Still compute/mark dirty; apply on explicit player action or safe explicit host request. A confirmed owned active screen may opt into bounded automatic re-show; demonstrate that escape, foreign replacement and input editing do not cause unwanted reopen. If capability cannot be verified, reject/disable automatic presentation with clear diagnostics and provide action-driven refresh. Do not label server state refresh as actual client live refresh. Input-bearing native dialogs default to no automatic replacement because unsent edits cannot be recovered; a deliberate opt-in destructive refresh, if offered, must be clearly documented. Animation uses exactly the same ownership, rate and input gates. Never use forced modal escape disabling as a substitute for ownership. Explicit close/timeout only closes the native screen when ownership can be established; otherwise invalidate logical session without closing an unrelated screen.

Paper equipment change, locale change and other stable events can invalidate corresponding keys; use actual event availability and post-update timing, no RPG stat formula baked into framework. Example external provider reads current attributes after equipment changes, updates one batch, and refreshes when safe. If event unavailable document explicit invalidation alternative. State values and content must remain current even when presentation deferred. Record dirty/render/send counters, last error and logical session state for diagnostics; do not log sensitive form contents.

## 7. Layout, conditions, fragments and lists

Native renderer maps supported Body text/item, input text/boolean/single-option/number-range, Notice, Confirmation, MultiAction and optionally DialogList/ServerLinks only when public APIs and semantics are verified. Provide supported native options: title, external title if available, escape policy, pause, after-action, widths, item decorations/tooltip, action columns, button width and tooltip. Validate actual runtime limits and document defaults/ranges. Avoid inventing arbitrary coordinates, CSS/Flex, disabled buttons or text fields that the client cannot represent. Unsupported features fail explicitly. Buttons are logical actions with independent label/tooltip and width; use `buttons` canonical YAML field; `actions` alias only if documented and conflicts rejected. Native close/back/cancel options are mapped according to actual API, not assumed events.

Body text canonical nested `text` supports provider dispatch; item uses nested `item`, optional description through TextProvider. Accept simple `value/lang` text shorthand only with unambiguous documented normalization; reject simultaneous forms. Conditions (`visible-when`, optional action guard) support typed state/context references and equality/comparison/existence, boolean composition with bounded depth, and Java predicates. Do not implement independent expression language; numeric/boolean Molang only if released Lexel exposes suitable typed evaluation, otherwise use typed state/computed values and document limit. Never stringify Components to parse booleans/numbers. Hidden actions still must be checked at execution; if native disabled presentation unsupported, use hiding or explicit guarded feedback, not fake disabled semantics.

Fragment registry holds reusable ordered body/button groups; compile includes, check unknown references/cycles and bounded expansion (suggest depth 32 and 1024 logical elements or lower native limit). Repeat over bounded list data via explicitly typed context/provider; child item/index keys are local to iteration, deterministic IDs and collision checks, no mutations of shared state during render. Pagination uses filtered list size, positive page size, bounded count, correct ceiling and empty state; clamp or reject invalid page consistently, reset/clamp page when data changes. Built-in next/previous actions use current scope and bounds. Provide Loading/Empty/Error/Confirmation views as ordinary composable definitions, not hard-coded business UI.

## 8. Buttons and actions

Separate `ButtonTemplate` (label, optional tooltip, width, ID, condition) from `ActionTemplate` (compiled executable plan). YAML built-ins and custom providers compile to the same action contract. Canonical callback form is `action: {type: callback, id: example:purchase, arguments: {...}}`. Registered named callbacks are data references, not executable YAML scripts. Code-only lambdas via Java builder bypass registry when desired; cannot serialize arbitrary functions. Unknown callback/action IDs fail compile. Validate provider-specific parameters at compile, validate dynamic values at action time.

Required built-ins: push, replace, back, close, refresh, set-state, remove-state, submit, message, sound, sequence, callback, next-page, previous-page. Native suggest-command, run-command, open-url only where actual API supports them and explicit security policy permits. Commands run as player, never console or privilege escalation by default; no arbitrary command interpolation of untrusted input; URL scheme allowlist (https/http as appropriate), no arbitrary file schemes. Client-native actions may bypass server callback; document lifecycle limitations and do not pretend they trigger guarded server work. Prefer server-side callback for state-changing operations. `sequence` executes ordered actions with bounded length/depth, stops on failure; terminal navigation/close must be last or explicitly terminate; no claim of transaction rollback for external effects. `submit` validates declared inputs and invokes registered callback or a compiled action; define commit policy and avoid committing raw input into authoritative state implicitly.

Built-in button presets: back, close, refresh, next-page, previous-page; confirm/cancel require explicit target behavior or documented cancel policy. Custom presets can be declared and referenced by `preset`; define permitted label/tooltip/width overrides, reject ambiguous action overrides and cyclic presets. Localized default labels via embedded Lexel-compatible definitions or configurable dictionary references; do not mutate supplied Lexel or require undocumented keys. Default labels work without consumer dictionary. Use the same TextProvider dispatch for labels and tooltips. Presets are convenience, not a second action engine.

ActionContext exposes player, current session, typed state scopes, immutable render snapshot associated with displayed revision, validated input, detached YAML arguments and current authoritative state access separately. Capture identity/revision/action ID at presentation, validate owner, current frame and revision, token lifetime and expected action. Reject stale, foreign, malformed, replayed or expired callbacks. Use actual Adventure/Paper callback options and lifetime; do not rely on client trust. Multiple-use buttons need explicit policy; side-effectful actions default to single-use/in-flight guard plus cooldown as appropriate. Revalidate permissions, conditions and authoritative prices/inventory at execution; framework cannot guarantee transaction idempotency of consumer business logic. Do not rerender before an async action result is validated against generation. Handle callback exceptions with context, safe user feedback and logging (no sensitive contents). No raw input as MiniMessage, SNBT, command or URL. Prevent reentrant concurrent navigation; document owner-thread serialization.

## 9. Inputs and optional providers

Native text input is mandatory; use actual DialogInput and DialogResponseView APIs. Support text, boolean, single-option and number-range; static and typed state/context initial values, localized labels, widths, max length, optional multiline if supported, option keys separate from labels, numeric bounds/step and finite validation. Input IDs unique per frame including expanded fragments. Treat all responses as untrusted: validate expected field types/keys, missing required values, length, allowed choices, range, step and applicable permissions. Do not accept arbitrary extra keys as state. Provide immutable InputValues with typed getters and absent semantics. Validation failure keeps prior committed state and can show safe error; preserve submitted values on rerender, never promise preservation of unsent client edits. Submit/cancel behavior explicit. No generic keystroke/change events unless API provides them.

Expose InputProvider SPI and typed InputRequest/InputResult with success, cancel and failure; integrate suspension/resume and exact-once completion. Native dialog form is primary; optional external input provider can suspend current session, then resume only if same session/frame remains valid. Late completion ignored, cancel policy restores previous view only if safe. AnvilGUI is optional, not required: first verify 26.4 artifact, mapping (Mojang vs Spigot), plugin loader and actual server behavior. If incompatible or unavailable, document why, keep native text input and SPI fully functional, do not add a broken dependency or NMS workaround. If verified, implement isolated Paper adapter using output click text, close callback, validated result, owned temporary items, no theft/duplication, no default preventClose, no duplicate close/resume. Use supplied Plugin and correct scheduler. No chat-input implementation required.

## 10. Animation and asynchronous state

Provide bounded timeline/frame animation and numeric interpolation (linear plus simple easing), with explicit tick/duration, loop/repeat count, start/stop, frame/session scope, and pause/resume behavior. Use monotonic elapsed ticks/time according to documented clock, not render count; handle lag, skip obsolete frames, avoid overflow, validate positive durations, finite numbers and bounded frames. Compile text/item frame templates once using same providers; render selected frame only. Expose animation values to Context under reserved names such as `animation.loading`; typed numbers can feed computed state. Item frames consumed by an explicitly defined item provider/reference or animation body, not by converting ItemStack to text. Support loading text, numeric progress and cycling item frames; text reveal must preserve Components/styles and Unicode if implemented, otherwise document as future effect. Do not implement broad animation DSL or resource-pack animations. No animation task survives frame/session close; suspended frames pause by default and resume according to policy. Animation can update logical state when presentation is unsafe, but no forced reopen; actual frame presentation obeys section 6. Test with deterministic clock/scheduler, not sleeps. Async state loaders provide loading/ready/error and generation checks as in section 5; no unbounded thread pools or blocking I/O on server thread.

## 11. YAML schema and gaml binding

Define versioned, documented declarative schema. Example bundle (exact fields may be refined consistently with tests and docs):

```yaml
config-version: 1
button-presets:
  profile-home:
    label: '<gold>Profile'
    action: {type: replace, target: profile}
fragments:
  profile-header:
    body:
      - type: text
        text: '<gold>[context:profile_name]'
views:
  profile:
    title:
      value: '<gold>Player Profile'
      lang: {ko_kr: {value: '<gold>플레이어 정보'}}
    options: {can-close-with-escape: true, pause: false}
    refresh: {policy: on-change, watch: [equipment, stats], min-interval-ticks: 5}
    layout: {type: multi-action, columns: 2}
    body:
      - {type: include, fragment: profile-header}
      - type: item
        id: held-item
        width: 48
        height: 48
        show-tooltip: true
        item: {type: example:equipment, slot: main-hand}
      - type: text
        text: {type: example:translation, key: profile.description}
    buttons:
      - id: stats
        label: '<aqua>Stats'
        action: {type: push, target: stats, context: {category: combat}}
      - id: rename
        label: '<yellow>Rename'
        action: {type: push, target: rename}
      - {preset: refresh}
      - {preset: close}
  stats:
    title: '<gold>Stats'
    body:
      - type: text
        text: '<red>Attack: [context:attack]'
    buttons:
      - {preset: back}
  rename:
    title: '<gold>Rename'
    inputs:
      - type: text
        id: nickname
        label: Name
        initial: {context: profile_name}
        max-length: 16
    buttons:
      - id: save
        label: '<green>Save'
        action:
          type: submit
          action: {type: callback, id: 'profile:rename'}
      - {preset: back}
```

Provide ViewDefinition/bundle/fragment/preset/animation/action definition data and gaml Serializer/Deserializer registration where appropriate. Preserve provider payload and localized source; exact generic TypeToken for compiled ViewTemplate deserializer, nested records/maps/lists. Reuse existing LexelGaml and ItemelGaml instead of duplicating schema parsing. Definitions serialize; executable templates, sessions, callbacks and live states do not. Reject unknown fields at owning schema boundary, duplicates where observable, wrong types and ambiguous shapes; document gaml null/duplicate semantics. Bound YAML tree depth, total nodes, strings, repeat/fragment/action expansions and input sizes reasonably; use gaml parser limits when available. No arbitrary class/script evaluation. Use source definition round-trip rather than reverse-engineering rendered output. Provide local configuration load/reload API and safe candidate publication; optional defaults merge through gaml actual APIs, preserve user config and do not fabricate method names.

## 12. Test plugin and verification

`test-plugin` is a separate reference consumer, not a published artifact. Use `xyz.jpenilla.run-paper` from run-task and `xyz.jpenilla.resource-factory-paper-convention` from resource-factory; centralize versions, generate `paper-plugin.yml` with correct main, name/version/api version, dependencies and permissions; use actual DSL. Configure `:test-plugin:runServer` for Paper 26.4, correct JDK and disposable loopback development server; ignore `test-plugin/run/` and generated server directories, logs/worlds/EULA files in `.gitignore`. Do not auto-start server during normal build/check. Do not auto-accept EULA on user's behalf. Package consumer runtime dependencies correctly, share host Adventure, avoid duplicate public classes. Test plugin uses only published/public Viewel APIs, no access to internal implementation for demos. Optional Ordel not required. Provide command(s) with permission checks, e.g. `/vieweltest profile`, `stats`, `rename`, `shop`, `list`, `animation`, `async`, `reload`, `debug`.

Demonstrate real player profile, actual held equipment and attribute recalculation on equipment changes, navigation context sharing/back, native nickname input (test state not actual account rename), item selection or safe demo shop/confirmation, localized text/items, custom provider and callback, repeated paginated list, bounded animation, asynchronous loading/error, reload and cleanup. Demo game changes must be explicit, permission-gated, and avoid destructive operations; validate actual client interactions separately. Provide manual verification matrix: ESC, close button, external inventory/dialog replacement, disconnect, disable, timeout, input editing during invalidation, old callback replay, duplicate submit, stale async completion, animation leaving frame, resource cleanup, locale change, equipment update and navigation. If no real client available, mark UX and visibility checks unverified; do not claim native live updates merely from mocked tests.

Automated tests: provider dispatch/defaults/unknown/duplicate and payload ownership; Builder/YAML parity and round-trip; shared state vs frame locals/back/replace and bounded stack; typed state, batch, computed DAG/cycles; invalidation coalescing, semantic equality, rate limit, deferred refresh, no foreign/closed screen reopen; deterministic animation/time/cleanup; async generation and cancellation; stale/foreign/replayed callbacks and validation; input bounds/types and no injection; presets and sequence terminal rules; fragment/repeat cycles/limits and pagination; immutable registry reload failure; external item copy; actual Paper Dialog construction and callback registration; host plugin disable/quit cleanup; optional integration absence; artifact consumer POM/module metadata. Use fake renderer/clock for pure logic, native server fixture for actual API linkage, real client for UX assertions. Do not confuse these levels.

Run `./gradlew clean test check build javadoc`, publication metadata and local consumer checks, test plugin JAR/descriptor inspection, and actual server smoke test where possible. CI builds/tests/Javadoc/consumer checks without needing secrets or running an interactive server. Document exact commands, resolved versions, success/failure and blockers. Verify no extra published modules, no accidental plugin descriptor in library jars, no private dependency leakage, and license notices. Use release workflow only configured, never actually publish without authorization.

## 13. Documentation and completion

README with installation, external plugin bootstrap and shutdown, minimal Java and YAML profile flow; docs for templates/schema, providers, session/state/navigation, reactive presentation and limitations, actions/presets, inputs, animation/async, gaml/reload, platform compatibility, packaging and test plugin. Public Javadoc must accurately state nullability, ownership, exception conditions, threading, callback lifetime, logical vs visible state and supported version capabilities. Include sample provider for third-party item and text, native input, preset and code-only callback, state/context sharing and equipment invalidation. Document safety defaults prominently: no general native partial refresh, no unsent input preservation, no unverified screen ownership, optional AnvilGUI only if proven. Include actual support matrix and exact test levels. Do not promise all features on older versions or smooth client animation without evidence.

Implement functionality, not just skeletons. Prioritize a working native vertical slice before expanding: compile -> open -> callback -> push/back -> input -> close, then state/reactivity, provider extensibility, lists/animations/async, YAML/reload and test plugin. If an upstream contract blocks a feature, keep working independent features, choose a minimal supported alternative, and report the limitation. No upstream modifications or duplicate Molang implementation. Update this specification only for confirmed public-contract decisions, explain deviations. Final Korean report: modules and API, actual dependencies and versions, YAML examples, provider/action usage, state/navigation, refresh capability and client verification, animation/input/AnvilGUI status, compatibility matrix, test plugin, commands run and results, artifact metadata, remaining limitations and deviations. Do not report unexecuted tests as passed.
