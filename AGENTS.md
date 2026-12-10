# Viewel — implementation specification and agent instructions

## 1. Purpose and scope

Viewel is a declarative, stateful, reactive Minecraft UI library built on gaml, Lexel and Itemel. It compiles YAML or Java declarations into reusable view templates and opens player-specific sessions. It owns navigation, state, rendering orchestration, input, actions, scheduling and lifecycle; it does not duplicate text, item or YAML engines.

Project: `viewel`; group and base package: `io.github.toxicity188.viewel`; initial version `1.0.0`; MIT license. Primary target: Minecraft/Paper 26.4. Use `api`, `paper`, and non-published `test-plugin`; add a pure-Java `resource-pack` module for the compiler (publish `viewel-resource-pack`). Preserve existing module and artifact contracts. The library has no plugin descriptor, automatic bootstrap or standalone plugin lifecycle; the consumer initializes it with its Plugin and closes it on disable. No Fabric, Velocity, inventory GUI renderer or required client mod. Keep the existing Native Dialog renderer as the default and add an opt-in resource-pack-backed Canvas renderer hosted in a native Dialog. This is a bounded logical-pixel scene, not an unrestricted HTML/GPU canvas. MCTest is development-only.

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
- Glyphwork: https://github.com/flyingfinger1/Glyphwork — inspect actual font, line composition, hit-testing, fallback and pack-generation implementations; verify 26.4 separately and respect licenses.
- BetterHUD: https://github.com/toxicity188/BetterHUD — WidthComponent, font/space/image composition and PackGenerator.
- BetterModel: https://github.com/toxicity188/BetterModel/tree/v3 — PackAssets, PackBuilder, PackResource, PackPath/Namespace and external pack lifecycle.
- DynamicUV: https://github.com/toxicity188/DynamicUV — portable namespace/resource/byte-output API and modern item models; not a font renderer or a required dependency.
- MCTest: https://mctest.coolerpromc.com/ ; https://mctest.coolerpromc.com/reference/tools — real client screenshots, structured screen queries and input; verify installed version and tool schema.
- AnvilGUI: https://github.com/WesJD/AnvilGUI — optional anvil input; check actual 26.4 and mapping support before use. The previously inspected tree had only `26_R1` and documented Spigot mapping requirements; do not infer compatibility from that.
- run-task: https://github.com/jpenilla/run-task ; resource-factory: https://github.com/jpenilla/resource-factory — test plugin tooling.

Gradle Kotlin DSL, wrapper, version catalog `gradle/libs.versions.toml` and `buildSrc` precompiled convention plugins. Pin resolved releases/builds where practical; identify snapshots and alpha dependencies honestly. JDK 25 toolchain; aim for Java 21 API bytecode and the lowest feasible Paper module bytecode, but do not claim Java 21 runtime compatibility if dependency variants or linkage require 25. Paper 26.4 is mandatory; assess earlier Dialog-capable Paper versions (including 26.3 and 1.21.7+ where feasible), verify actual host Adventure and Lexel/Itemel compatibility. No claim of support before native validation. No Spigot or Folia support claim without evidence.

`api` exposes necessary gaml, Lexel, Itemel and Adventure types, not Paper classes. `resource-pack` is pure Java and owns asset decoding, glyph/font generation, immutable resource output and metrics; no Paper dependency. `paper` depends on api and resource-pack as appropriate, uses Paper as host-provided, implements native and Canvas rendering and lifecycle. Keep dependency direction acyclic; place logical layout contracts in api and implementations where appropriate. `test-plugin` consumes public APIs and is not published. Use Vanniktech Maven Publish for `viewel-api`, `viewel-resource-pack` and `viewel-paper`, sources/Javadoc JARs, license/third-party notices and accurate POM/module metadata. No relocation of shared public API types. If optional AnvilGUI is proven compatible and embedded, isolate/relocate only its private implementation, preserve reflection classes, notices and mapping requirements; never minimize blindly. Verify independent artifact consumers using both metadata and POM. Keep shared convention plugins small and module scripts specific.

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

First implement a native Paper 26.4 compatibility probe using released API and a real client where available. Check actual Dialog types, `showDialog`/close behavior, `DialogResponseView`, callback lifetime and uses, `afterAction`, input preservation, escape closure, foreign screen replacement, and whether any supported API establishes current client screen ownership or partial updates. Inspect source if necessary. Record results; do not infer visibility from a server-side map, a successful send, `canCloseWithEscape(false)`, or timeout alone. No direct NMS/packet interception or speculative protocol layer in v1. Native Dialog support begins only on versions with a verified usable API; no fake inventory fallback. Canvas is subject to these same presentation rules; a body glyph callback or `afterAction: NONE` is not proof of durable screen ownership.

Server state updates and client presentation are separate operations. Provide MANUAL, ON_CHANGE, ON_ACTION, INTERVAL policies plus explicit `refresh` and `invalidate(player,key)`. Declare watch keys at view/element/provider level; unknown dependency tracking conservatively invalidates the view rather than inventing Lexel AST inspection. Coalesce same-tick invalidations, use bounded minimum transmission interval (suggest 5 ticks), compare rendered semantic content before sending, exclude freshly generated callback tokens from equality, include action/arguments/visibility changes that affect behavior. Use one bounded scheduler/dirty queue per engine or equivalent measured design; no per-element repeating task. No busy polling all online players. Schedule on Paper owner thread; distinguish Folia support if absent.

**Default presentation safety:** when no reliable screen ownership/closure signal exists, unsolicited automatic re-show is disabled. Still compute/mark dirty; apply on explicit player action or safe explicit host request. A confirmed owned active screen may opt into bounded automatic re-show; demonstrate that escape, foreign replacement and input editing do not cause unwanted reopen. If capability cannot be verified, reject/disable automatic presentation with clear diagnostics and provide action-driven refresh. Do not label server state refresh as actual client live refresh. Input-bearing native dialogs default to no automatic replacement because unsent edits cannot be recovered; a deliberate opt-in destructive refresh, if offered, must be clearly documented. Animation uses exactly the same ownership, rate and input gates. Never use forced modal escape disabling as a substitute for ownership. Explicit close/timeout only closes the native screen when ownership can be established; otherwise invalidate logical session without closing an unrelated screen.

Paper equipment change, locale change and other stable events can invalidate corresponding keys; use actual event availability and post-update timing, no RPG stat formula baked into framework. Example external provider reads current attributes after equipment changes, updates one batch, and refreshes when safe. If event unavailable document explicit invalidation alternative. State values and content must remain current even when presentation deferred. Record dirty/render/send counters, last error and logical session state for diagnostics; do not log sensitive form contents.

## 7. Layout, conditions, fragments and lists

Native renderer maps supported Body text/item, input text/boolean/single-option/number-range, Notice, Confirmation, MultiAction and optionally DialogList/ServerLinks only when public APIs and semantics are verified. Provide supported native options: title, external title if available, escape policy, pause, after-action, widths, item decorations/tooltip, action columns, button width and tooltip. Validate actual runtime limits and document defaults/ranges. For native views, avoid inventing arbitrary coordinates, CSS/Flex, disabled buttons or text fields that the client cannot represent. Canvas-only positioning and disabled visuals are defined in sections 14–20; do not advertise native support for them. Unsupported features fail explicitly. Buttons are logical actions with independent label/tooltip and width; use `buttons` canonical YAML field; `actions` alias only if documented and conflicts rejected. Native close/back/cancel options are mapped according to actual API, not assumed events.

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

Provide bounded timeline/frame animation and numeric interpolation (linear plus simple easing), with explicit tick/duration, loop/repeat count, start/stop, frame/session scope, and pause/resume behavior. Use monotonic elapsed ticks/time according to documented clock, not render count; handle lag, skip obsolete frames, avoid overflow, validate positive durations, finite numbers and bounded frames. Compile text/item frame templates once using same providers; render selected frame only. Expose animation values to Context under reserved names such as `animation.loading`; typed numbers can feed computed state. Item frames consumed by an explicitly defined item provider/reference or animation body, not by converting ItemStack to text. Support loading text, numeric progress and cycling item frames; text reveal must preserve Components/styles and Unicode if implemented, otherwise document as future effect. Do not implement a broad animation DSL. Resource-pack-backed visual effects may be added under sections 14–20 only when the actual font/texture loading path is verified; never assume `.png.mcmeta` animates bitmap font textures. No animation task survives frame/session close; suspended frames pause by default and resume according to policy. Animation can update logical state when presentation is unsafe, but no forced reopen; actual frame presentation obeys section 6. Test with deterministic clock/scheduler, not sleeps. Async state loaders provide loading/ready/error and generation checks as in section 5; no unbounded thread pools or blocking I/O on server thread.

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

Run `./gradlew clean test check build javadoc`, publication metadata and local consumer checks, test plugin JAR/descriptor inspection, and actual server smoke test where possible. CI builds/tests/Javadoc/consumer checks without needing secrets or running an interactive server. Document exact commands, resolved versions, success/failure and blockers. Verify only the three declared library modules are published, no accidental plugin descriptor in library jars, no private dependency leakage, and license notices. Use release workflow only configured, never actually publish without authorization.

## 13. Documentation and completion

README with installation, external plugin bootstrap and shutdown, minimal Java and YAML profile flow; docs for templates/schema, providers, session/state/navigation, reactive presentation and limitations, actions/presets, inputs, animation/async, gaml/reload, platform compatibility, packaging and test plugin. Public Javadoc must accurately state nullability, ownership, exception conditions, threading, callback lifetime, logical vs visible state and supported version capabilities. Include sample provider for third-party item and text, native input, preset and code-only callback, state/context sharing and equipment invalidation. Document safety defaults prominently: no general native partial refresh, no unsent input preservation, no unverified screen ownership, optional AnvilGUI only if proven. Include actual support matrix and exact test levels. Do not promise all features on older versions or smooth client animation without evidence.

Implement functionality, not just skeletons. Preserve the working native vertical slice (compile -> open -> callback -> push/back -> input -> close), state/reactivity, providers, lists/animations/async, YAML/reload and test plugin. For the expansion, follow the vertical-slice and client acceptance gates in sections 14–20 before generalizing widgets. If an upstream contract blocks a feature, keep working independent features, choose a minimal supported alternative, and report the limitation. No upstream modifications or duplicate Molang implementation. Update this specification only for confirmed public-contract decisions, explain deviations. Final Korean report: modules and API, actual dependencies and versions, YAML examples, provider/action usage, state/navigation, refresh capability and client verification, animation/input/AnvilGUI status, compatibility matrix, test plugin, commands run and results, artifact metadata, remaining limitations and deviations. Do not report unexecuted tests as passed.


## 14. Resource-pack Canvas expansion: architectural contract

This section and sections 15–20 extend the original native-first requirements; they do not replace existing working API or YAML. Inspect the current local repository, its actual compile/render/present/callback paths and the existing test plugin resource `profile.yml` (locate its actual path under `test-plugin/src/main/resources/`) before changing code. Keep existing native views unchanged (`renderer` absent means native). Add explicit `renderer: canvas` and a bounded `canvas` declaration. Both renderer types share the same session, frame stack, immutable render Context, State, provider dispatch, action plans, callback guards, input validation, animation, async generation, reload and shutdown machinery. Do not create a second session manager or text/item parser. A native input subview opened from a Canvas view uses the same session; back restores the prior Canvas frame and its locals. Render logical content without side effects, then present through the existing platform lifecycle. Where signatures differ from earlier proposals, preserve real working APIs and add the smallest extension. No direct NMS/packet interception or production client mod. Shader-free font composition is the baseline; never replace Minecraft shaders or GUI sprites by default. An optional future shader backend requires explicit collision/version review, not part of mandatory acceptance.

First prove a tiny vertical slice on real Paper/Client 26.4: compile PNG -> bitmap provider and space provider -> place two sprites at different X/Y -> click each and verify server callback identity -> test edge, overlap, tooltip and scroll -> show native input and return. Inspect Glyphwork's actual `SceneRenderer`, line composition, shift fonts, glyph allocator and hit-testing evidence. Its 26.3 behavior (glyph boxes, last clickable glyph, alpha-1 hitboxes, body afterAction) is a hypothesis for 26.4, not a guaranteed protocol contract. Verify before implementing the general renderer; if unsupported, isolate the failing capability, use a tested alternative/native fallback and document exactly what remains unavailable. Do not claim arbitrary pixel UI from a screenshot without interaction tests.

## 15. Assets, glyphs and resource-pack compiler

Input roots: consumer-supplied Path or classpath/resource source (no dependence on a plugin data folder in the pure compiler). Support declarative `assets.yml`, `themes/*.yml`, `assets/**/*.png`, optional licensed fonts and view bundles. Resolve paths within the supplied root, normalize namespace/resource IDs, reject absolute/traversal/backslash paths, symlink escapes, duplicate IDs and invalid images. Limit encoded size, decoded pixel count, atlas size, total glyphs/providers, vertical range, entries and total bytes; expose documented bounds, validate before allocation, report source path and asset ID. Close all streams. No network asset loading at render. Do not redistribute Mojang assets or third-party fonts without permission; reference client-provided resources only where verified. Demo art must be original or have explicit license/attribution.

Compile PNGs into deterministic bitmap font providers, optionally atlases grouped by cell dimensions and ascent/height. Track actual Minecraft advance (including transparent edges, scale, spacing, bold/italic effects where applicable) and logical visual rectangle separately from texture dimensions. Use namespaced fonts and private-use Unicode code points, code-point-safe iteration, stable allocation sorted by IDs/variant keys, bounded finite variant sets; avoid collisions with space/hit glyphs and within each font. Use positive and negative space advances (bounded decomposition, e.g. powers of two) for horizontal positioning. Vertical positioning uses verified bitmap height/ascent and text line offsets; reuse bounded variants rather than a font per player or every possible layout coordinate. Preserve styled Adventure Components, Unicode and localized Korean/English. Use a measured font metrics registry (including consumer-provided font metrics and vanilla glyph widths where available); document limitations for unknown fonts, client resource overrides, bidi/combining glyphs and non-text components. Never flatten all Components to plain text to compute width. For unknown metrics use explicit size/overflow policy or native fallback. Test actual client text centering and wrapping, not Java AWT width as a substitute for Minecraft metrics.

Compile image/sprite, sprite sheets/frame indexes, panel/button nine-slice (fixed corners, tiled/stretched edges and center, explicit border insets), progress-bar tracks/fill, item-slot backgrounds, icon and theme variants. Prefer sharing sprites and atlas regions; bound any precomputed width/height variants. Do not generate glyphs or packs per render, per player, per state value or per animation frame at runtime. Dynamic bars use bounded precompiled fill segments or supported composition, not arbitrary runtime image generation. If custom TTF/OTF or native font reference requires different providers, verify the actual format and font license and document supported ranges; font/texture animation `.mcmeta` is optional only after client proof. No global vanilla GUI or shader overrides by default.

Suggested source schema (adapt exact names to existing compiler conventions and document them):

```yaml
namespace: example_ui
images:
  attack: {file: icons/attack.png, width: 16, height: 16}
  portrait-frame: {file: panels/portrait.png}
nine-slice:
  panel: {file: panels/parchment.png, border: 6}
  button: {file: buttons/normal.png, border: 4}
  selected: {file: buttons/selected.png, border: 4}
fonts:
  title: {file: fonts/title.ttf, size: 12}
```

Produce immutable `CompiledResourcePack` (name may follow current conventions) with resource entries, asset/glyph/metric mapping, target version/format and stable content revision. Pure compiler is usable without Minecraft runtime; platform-specific format/capability data is supplied explicitly. Separate source assets from generated files. In-memory bytes are defensively owned; lazy suppliers must be repeatable, deterministic and independent of closed streams. Report font/provider/glyph count, atlas dimensions and pack size; cache by input hash and target settings, never by player. Detect incomplete or invalid output before publishing a candidate; keep prior good output on failure.

## 16. External pack pipeline, export and client delivery

Follow DynamicUV's portable resource-output approach, BetterModel `PackResource`/`PackBuilder` path + estimated size + Supplier contract, and BetterHUD `PackGenerator` map output. These are reference contracts, not mandatory runtime dependencies. Expose a public path + bytes/supplier `PackEntry`/`PackSink` API, `entries()`, `toMap()` (defensive byte copies), `writeTo(PackSink)`, directory export and standalone ZIP export. Paths are normalized pack-relative POSIX names; use standard `assets/<namespace>/font/...`, `textures/...`, optionally `models/` and `items/` only if needed by verified assets. Provide a separate asset-only contribution mode without root `pack.mcmeta`/`pack.png`; host pack owns metadata, overlay version ranges and final archive. Standalone ZIP generates correct version-specific `pack.mcmeta` using actual 26.4 format; do not assume one integer format fits all versions. Preserve host metadata and overlays; no silently concatenated incompatible provider arrays. Duplicate identical bytes can deduplicate; different bytes at the same path fail by default, with an explicit conflict policy if offered. A sink cannot infer external collisions unless given existing entries: document responsibility and provide merge validation over maps/entries. Do not blindly replace `assets/minecraft/` files. Stable ZIP order/timestamps and content hash; safe export paths, bounded ZIP entries/bytes, atomic replacement where possible. Verify exported entries and ZIP directory structure. Provide a BetterModel adapter example using `PackAssets.add(path, estimatedSize, supplier)` and BetterHUD-style Map example; inspect real overload and lifecycle before claiming direct integration. Unit-test mock sink and conflicts; optional actual integration only if available and separately report.

Pack compiler must not host or send packs by default. Expose pack revision/hash and host-owned delivery/readiness contract. Paper module may track actual pack UUID/status events and accept an explicit external-host readiness notification tied to the exact merged pack revision/manifest; never infer readiness from join or generic success of unrelated pack. Pending, accepted/downloaded and successfully loaded are distinct. Canvas may present only after the expected mapping is loaded; pending/declined/failed/unavailable use documented Native fallback or refuse safely if none exists. Keep same session, actions and state when falling back. On reload atomically pair compiled UI registry with corresponding pack revision. A session pinned to old glyph mapping cannot render Canvas once the client no longer has that mapping; defer, use compatible fallback, or explicitly migrate/close logical session safely. No reusing glyph IDs under an incompatible loaded pack, no automatic player pack push by library, no removing unrelated packs.

The test plugin is the standalone pack host: read actual source resources, generate ZIP, calculate SHA-1 of served bytes, use content-addressed URL and unique/known pack identity, serve through a small loopback-only HTTP server (configurable host/port for authorized test environment), send via verified Paper/Adventure API, wait for matching successful load status before opening Canvas. Do not accept arbitrary request paths or expose filesystem; serve only intended ZIP, close server/executor on disable. No hardcoded public URL, no production deployment or unrelated pack replacement. Test failure/decline/reload and native fallback. Ordinary build/check does not start server or client.

## 17. Logical Canvas layout and widgets

Define integer Minecraft GUI logical pixels, origin top-left inside the bounded scene, not physical framebuffer coordinates. `Rect`, size/constraints and layout result (immutable per render) or equivalent; separate measure/arrange from paint and hitbox generation. Support Absolute (`x/y/w/h`), Row, Column, Grid, Stack, Anchor/alignment, padding/margin/gap, fixed and bounded intrinsic sizes. Specify deterministic sizing, alignment, overflow/clipping policy (reject or explicit truncation/clip only if representable), text wrap/ellipsis and z-order; no unsupported percentage screen positioning or arbitrary client window queries. Bound recursive layout depth, expanded elements, coordinates, dimensions, glyph count and final Component size. No duplicate layout calculations for click regions; paint and hitboxes derive from one resolved rectangle tree. Dialog viewport may scroll; do not claim fullscreen or physical pixel placement. Test multiple GUI scales/resolutions and small viewport overflow. Keep logical IDs stable across frame changes and repeated list entries. No assumptions about scissor, pointer motion, wheel events or continuous drag beyond actual public API.

Canvas widgets: image/sprite, text, panel, button, icon-button, progress, item-slot, checkbox, tabs, list/grid and spacer. Reuse existing conditions, fragments, repeat, page actions, button presets and provider/action compiler; do not build duplicate logic. Theme supplies panel/button/slot assets, font/color, normal/selected/disabled presentation, spacing and optional fallback styles. Disabled/hidden actions cannot execute even if a stale client glyph remains clickable; server revalidates current condition and authority. Selected state is explicit state, not mouse hover. Real hover tooltip via Adventure events; dynamic hover texture only if actually supported; no synthetic server pointer events. Native inputs remain the default for text and complex controls. A Canvas input opener uses existing push/suspend/submit/back and same Context; do not draw a fake editable field as working input. Reference `rename` mockup shows a native-input handoff, not custom Canvas keyboard capture.

An item-slot uses existing ItemProvider to obtain real owned ItemStack for actual item tooltip and count; a separate namespaced Sprite/Icon resolver maps known vanilla/custom item identity to precompiled artwork. Provide custom icon provider registration if necessary. Never serialize arbitrary 3D ItemStack to a screenshot in the render loop or imply arbitrary custom model rendering. Missing icon -> documented placeholder or Native Item Body; empty equipment -> explicit empty slot, not invalid item. Use real item HoverEvent where supported. Player head imagery uses verified native object component or known static sprite/fallback; no render-thread network calls. Demo assets may use illustrative gear silhouettes; real gear and attribute values must come from the existing providers, not fake labels baked into images.

Example extension shape, field names may be refined without breaking native YAML:

```yaml
views:
  profile:
    renderer: canvas
    theme: rpg
    canvas: {width: 352, height: 224}
    elements:
      - {type: panel, x: 0, y: 0, width: 352, height: 224, style: journal}
      - {type: text, x: 18, y: 16, text: {type: 'demo:name'}}
      - type: item-slot
        x: 18
        y: 48
        width: 64
        height: 64
        item: {type: 'demo:head'}
      - type: button
        x: 18
        y: 160
        width: 100
        height: 24
        label: {value: Stats, lang: {ko: {value: 능력치}}}
        action: {type: push, target: stats, context: {origin: profile}}
      - {type: button, x: 240, y: 192, width: 92, height: 20, preset: exit}
    # Use the existing native body/buttons as explicit fallback or a linked native definition;
    # normalize this contract in one compiler; do not silently drop actions.
```

Extend gaml source-definition round-trip for Asset/Theme/Layout/Canvas Widget and provider payloads. Native YAML remains backward compatible. Java builder reaches same validation/compile path; code-only callbacks still not serializable. Keep schema version and migration policy explicit; do not overwrite existing profile.yml without preserving its behavior.

## 18. Canvas presentation, click semantics, reactive updates

Compose the scene using tested Adventure glyph/space/text Components in a Dialog body, enough logical lines/width for scroll and hit-testing, stable paint order, and click/hover events attached only to intended elements. A glyph's advance, visual bounding box and clickable box are not interchangeable; verify actual client behavior. For overlapping interactive rectangles use deterministic z-order or reject ambiguous overlap; noninteractive decorations must not steal clicks or inherit callbacks accidentally. If using almost-transparent hit glyphs, verify client alpha threshold and clickable bounds on 26.4, including edges and negative space. Bind clicks to existing session/frame/revision/action callback guard, not raw privileged commands. Preserve tooltip and style; verify coordinate clicks, not just native widget snapshots. Test interior, boundary, outside, disabled, transparent area, overlapping, scrolled and different GUI scale cases. Avoid using click event inheritance from container root. Handle `afterAction` according to actual client semantics and keep lifecycle safety in section 6.

Canvas reuses State/Computed State/Provider invalidation and animations. Layout/paint invalidation may be partial internally, but actual Dialog send is full unless verified otherwise. Compare semantic output excluding volatile callback token strings; include hitbox/action semantics and pack revision. Coalesce changes, rate limit sends, avoid frame reallocation if nothing changed; never generate new pack per state. No unconditional periodic reopen; preserve ownership/input safety and cancel old callbacks/animations. On uncertain native ownership, compute latest stats/frames and present only via safe explicit action/host request; report real live-update limitations. An animation preview may be action-driven if automatic send cannot be established. Test actual rendered sequence separately from logical timeline. No unsupported claims of client-side bitmap animation, arbitrary hover listeners, continuous slider drag or input preservation.

## 19. Reference RPG screens and test plugin acceptance

Use the existing test plugin resource `profile.yml` under `test-plugin/src/main/resources/` (discover its actual relative path in the repository) as the authoritative behavior contract and `reference-ui/` as the design target. No replacement profile YAML is supplied with this package. Modify or extend the existing resource in place as needed, preserving user changes and native fallback behavior; do not create a duplicate root-level profile.yml. If the current resource differs from the reference manifest, use the current repository definitions and reconcile the design mappings without reverting existing functionality. The references are vector design mockups (352×224 logical scene, preview PNGs at 3x), not actual client screenshots or production textures. Recreate their visual hierarchy using independently reusable assets, font and layout primitives, not one large screenshot/glyph with hardcoded text or fake click regions. The artwork, exact colors and sample numerical values are illustrative; match functional layout and visual style within verified Minecraft limitations. Keep original native views as fallback and preserve all existing route IDs, provider IDs, callback IDs, button presets and context arguments. Read the actual test plugin's implementations before changing them; don't invent new provider payload semantics or replace real state with demo constants. Extend existing registrations only where necessary for numeric metrics/icon resolution; use real server stats for live tests. All screens retain English/Korean localization. The reference layout table and manifest are design guidance, not a separate runtime schema.

Required original routes and bindings:
- `profile`: `demo:head`, `demo:name`, `demo:vitals`; push `stats`, `equipment`, `rename`, `animation`, `async`, `list` with `{origin: profile}`; `exit` preset. Portrait, vitals, six clear navigation buttons and close.
- `stats`: `demo:attribute` keys `attack`, `armor`, `speed`, `movement`, `health`; `changesLabel`, `demo:progress`; push equipment with `{origin: stats}`, `update`, `return`. Five distinct attribute rows and progress/change display; use actual units, no fake percentages for unbounded attributes.
- `equipment`: `demo:equipment` slots `HAND`, `OFF_HAND`, `HEAD`, `CHEST`, `LEGS`, `FEET`; `demo:equip`, `update`, `return`. Six clearly labeled slots, actual gear tooltip and toggle test gear. Use explicit empty representation; test inventory safety and real attribute changes.
- `rename`: native `nickname` text input initialized by Context `nickname`, max length 16; `submit` -> `demo:save`, back with localized Cancel. Use native input handoff from styled UI; return to original session, preserve submitted state. Do not claim arbitrary pixel input control.
- `animation`: `demo:frame`, `demo:frame-item`, `demo:progress`, interval 5 ticks minimum as configured; `demo:pause`, `demo:restart`, `demo:stop`, push stats with `{origin: animation}`, `update`, `return`. Render distinct frames and numeric progress where safe, test pause/resume/stop, navigation cleanup.
- `async`: `demo:status`, `demo:load`, `demo:fail`, `update`, `return`. Show Loading/Ready/Error, retry and stale-result rejection; don't hardcode status into art.
- `list`: repeat source `names`, `[context:item]`, page-size 5; previous-page, next-page, `return`. Render five data rows, correct page bounds and disabled/hide boundary behavior.

Create original reusable pixel-style RPG PNG assets: ornamental panel frame, background, normal/selected/disabled buttons, 6 slot frames, attribute icons, progress track/fill, navigation glyphs and optional frame sprites. Use an original restrained dark/brass theme consistent with references; readable Korean and English, legible text contrast. Export actual resource-pack ZIP from test plugin project resources and deliver locally to real client. Verify existing native routes and all provider/callback IDs still work. Explicit permission gates on demo gear changes; no production inventory modifications. Include screenshots of actual client and reproducible asset compiler inputs; do not present supplied design mockups as actual screenshots.

## 20. MCTest end-to-end workflow and completion gates

Set up MCTest MCP using its actual current official installation instructions, verify tool names/parameters and compatible client build, launch local disposable Paper and matching client; 26.4 first, verified older matching pair only when needed (record differences, never claim 26.4 Canvas validated by 26.3). MCP is test infrastructure only; no production dependency or requirement for ordinary players. Bind bridge, server, HTTP pack host locally; do not change production worlds/account or accept EULA on behalf of user. If MCP registration requires agent restart/manual approval, document exact steps and continue independent tests. Ignore server/client dirs, caches/logs/worlds and transient screenshots; retain selected reproducible evidence under a documented location, not credentials or full worlds.

Run actual MCTest sequence: start server and load pack -> confirm matching successful load -> open profile -> click each custom position -> stats -> equipment toggle -> verify real attribute values and state change -> return/back -> rename native input and save/cancel -> animation pause/resume/restart/stop and leave -> async load/fail/retry and navigate away -> list page boundaries -> close/ESC -> verify no stale callback or reopen. Test pack decline/fail, external screen replacement, reload with changed mapping, multiple GUI scales/window sizes, Korean/English, tooltip, transparent glyph hitboxes, click corners/outside/overlap, empty slots, long text. If automatic presentation cannot safely be verified, explicitly show safe refresh and label live updates unsupported; do not bypass existing safety gates to satisfy visual reference. Measure actual animation flicker and input loss; distinguish logical state updates from actual client frames. Use structured `mc_snapshot` when useful; Canvas glyphs may not appear as widgets, so coordinate input and server callback diagnostics are mandatory. Default screenshots `maxSize: 768`, repeated frames 512–768, precise glyph/text/tooltip 1280 or local original PNG only as needed; verify actual MCTest schema; no duplicate large images in model context. Use stable resolution, GUI scale, locale and pack hash for comparisons; screenshot evidence is not a substitute for interaction assertions. Fix root cause, rebuild and rerun same failing scenario. Record before/after and actual server state. Do not claim tests not executed.

New automated tests: deterministic glyph allocation/metrics/space decomposition/atlas/nine-slice, invalid PNG/path/namespace/limits, font/provider JSON and target metadata, ZIP reproducibility and SHA-1, asset-only sink collision and defensive ownership, logical measure/arrange/overflow and hitbox overlap, layout/Builder/YAML round-trip, custom provider and real item tooltip mapping, callback generation and disabled action, pack readiness/revision mismatch and fallback, native/Canvas navigation and lifecycle, animation/async/invalidation gates. Preserve all original tests. `./gradlew clean test check build javadoc`, local publications/consumer POM+metadata, descriptor/license checks; verify generated ZIP contents and actual Paper server. Use actual native client for visual/interactive acceptance. Document `docs/resource-pack.md`, `assets.md`, `canvas.md`, `layout.md`, `widgets.md`, `themes.md`, `pack-integration.md`, `client-testing.md` plus existing docs. Report exact versions, pack size/hash, font/provider/glyph count, tested UI routes, actual screenshots, server/client/automated test distinction, compatibility and limitations. Deliver working code and resources, not just a plan. No upstream edits or remote publication without permission.
