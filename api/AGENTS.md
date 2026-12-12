# Viewel API instructions

Read the [root instructions](../AGENTS.md) first. This module owns platform-neutral declarations, compilation and logical contracts. For platform behavior and renderer integration, follow [Paper](../paper/AGENTS.md), especially sections 6, 14 and 23–24. For pack output and metrics, follow [resource-pack](../resource-pack/AGENTS.md).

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

YAML and declarative Java builders converge on one compiler. Definitions are typed source records after Stage 1; preserve detached gaml tree nodes only at opaque provider/renderer payload boundaries (section 22). Compile provider dispatch, text and item templates, predicates, action plans, fragments and animation frames once. Resolve registry references and validate all branches before publishing a registry; no repeated YAML parsing in render. Registries are immutable snapshots; duplicate keys and unknown IDs fail with definition/path/provider diagnostics. Existing sessions pin the registry and engine references used to create them. Reload validates a complete candidate before atomic swap for new sessions; existing sessions retain old definitions by default. No implicit migration of open sessions. Failed reload retains the old registry; no partial publication or destructive save on validation failure.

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

Expose InputProvider SPI and typed InputRequest/InputResult with success, cancel and failure; integrate suspension/resume and exact-once completion. Native dialog form is primary; optional external input provider can suspend current session, then resume only if same session/frame remains valid. Late completion ignored, cancel policy restores previous view only if safe. AnvilGUI integration is mandatory in Stage 2 where the verified runtime supports it; Stage 1 preserves the existing demo bridge. Verify the exact 26.4 artifact, mapping (Mojang vs Spigot), plugin loader and actual server behavior; see sections 21–25. If incompatible or unavailable, document why, keep native text input and SPI fully functional, do not add a broken dependency or NMS workaround. If verified, implement isolated Paper adapter using output click text, close callback, validated result, owned temporary items, no theft/duplication, no default preventClose, no duplicate close/resume. Use supplied Plugin and correct scheduler. No chat-input implementation required.

## 10. Animation and asynchronous state

Named `track` and `tween` bodies compile into typed bindings. Register Java animations with `AnimationKey<T>` and preserve the sample type through the session API. Run animation-independent computations before sampling and animation-dependent computations after sampling. Each frame owns its `FrameAnimations`; renderers and widgets consume the sampled context. Preserve the legacy finite `animation` text body. See [the schema](../docs/animation.md) for control and timing contracts.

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

### 21.1 Public package boundaries and documentation

Keep `Viewel`, the engine entry point, and a coherent engine builder at the root; use responsibility-based packages, not one package per trivial type. Suggested package map (adapt to actual code, document departures):

- `view` — ViewTemplate, ViewBuilder, ViewContent, logical body/button templates and rendered values (subpackages `body`/`button` only if justified).
- `definition` (or `data.raw`) — immutable source records and discriminated definitions; `definition.canvas` for recursive source layout nodes if useful. Source data must not hold runtime Player, executable callbacks or Bukkit objects.
- `action` — ActionTemplate/ViewAction, ActionContext, ActionProvider, built-in action plans and callback contracts; internal compiler implementation not advertised as public extension API.
- `input` — typed input definitions/templates/rendered input values, InputValues, InputProvider, InputRequest and InputResult, validation and cancellation contracts.
- `provider` — text/item providers, common compile context and registration contracts; no duplicate functional interfaces with indistinguishable purpose.
- `session` — ViewSession, lifecycle, navigation and diagnostics; `state` — StateKey, ViewState, ComputedState, LoadResult and state/provider contracts; `animation` — Timeline and easing; `render` — Renderer SPI, capability and presentation request/result/handle contracts; `layout` — CanvasLayout, geometry and resolved widget types; `gaml` — binding registration and narrow adapters; `internal` — compiler and implementation helpers when not public API.
- `paper` — public PaperViewel/bootstrap and intended Paper integration configuration; `paper.internal` (subpackages for session/render/input when useful) — native Dialog, canvas and eventually Anvil implementations. Keep platform details outside api. `pack` module keeps its independent portable contracts; separate asset/font internals only when useful.

Create English package-info.java for each meaningful public package (including existing pack and Paper packages), describe purpose, stage/ownership, extension points and example where helpful. Mark non-contract implementation packages/types with the project's established JetBrains @ApiStatus.Internal or equivalent; internal package name alone is not an access restriction. Use existing annotation conventions; add compile-only annotations only if required and verified in published metadata. Use @NotNull/@Nullable, @since, @param, @return, @throws and accurate ownership/thread/lifecycle docs for public members. Document record components, factories, absence versus wrong type, order, immutable snapshot versus unmodifiable view, callback reentrancy and errors. Prefer records for values, sealed interfaces for closed families, open interfaces for external SPI. Do not seal plugin extension points. Use var/imports and formatting consistent with the repository Java style; avoid fully qualified names in ordinary signatures and wildcard imports where conventions disallow them. No blanket suppression or fictitious @Contract purity. Keep the public surface small; avoid unnecessary manager classes, service locators and facade duplication. Update imports in all modules, tests, examples, independent consumers and docs. Provide migration table old class -> new class and before/after source examples. This is pre-1.0 cleanup: intentional Java source/binary breaks may be accepted and documented; do not maintain parallel legacy implementations solely for old package names. Preserve existing YAML config-version 1, provider/action IDs and behavior; do not silently break deployed configs.

## 22. Typed declarations, binding and compilation

Reference BetterModel v3 `api/src/main/java/kr/toxicity/model/api/data/raw` at `5d35efdabd9c45e9298e0c6e28803c4dbb668de0`: ModelData is a record of typed metadata/elements/textures/etc. with a configured Gson and conversion into ModelBlueprint; ModelOutliner is a sealed Reference/Tree hierarchy whose small adapter delegates ordinary fields to Gson; ModelFace and package-info.java illustrate record documentation and raw-to-blueprint boundaries. Borrow the pattern, not Gson or BetterModel dependencies. Use gaml's actual record binding, `io.github.toxicity188.gaml.annotation.SerializedName`, `NamingPolicy.LOWER_CASE_WITH_DASHES`, `failOnUnknownProperties`, exact TypeToken, directional adapters or TypeAdapterFactory only where needed. Verify released 1.0.0 behavior (missing primitive, explicit null, record constructor, enum wire names, generic collections, adapter delegation, duplicate/unknown fields and path errors) with tests before choosing defaults. Do not assume master-only APIs are released. Never add Gson as a second YAML binder.

Pipeline: YAML tree at boundary -> typed source records -> reference resolution/validation/compilation -> reusable templates/plans -> detached rendered values/layout -> registered platform renderer. A source record may be constructed from Java without YAML; Java builder and YAML converge on common validators and compiler/plan primitives, but executable Java callbacks/templates are not serialized and need not be converted into raw YAML to share those primitives. Ordinary source records bind automatically; only scalar-vs-object shorthands, type discriminators, external payloads, typed literal/context values and true schema exceptions require small symmetric adapters. Delegate known subtype fields back to gaml via its actual context API; prevent adapter recursion; write canonical existing wire shape (type discriminator, aliases, order where meaningful), not Java class names. Bound input depth, collection size and polymorphic recursion before dangerous allocation. Keep source data and compiled plans separate; pure source binding must not invoke providers, resolve players or construct native screens. Typed binding and schema validation happen before registry publication, with view ID and YAML path in diagnostics.

Suggested source types (names illustrative): ViewBundle(configVersion, views, fragments, buttonPresets), ViewDefinition(title, body, buttons, inputs, layout, options, refresh, renderer settings); TextDefinition and ItemDefinition references reuse Lexel ComponentDefinition and Itemel ItemDefinition where applicable, with custom provider references containing a validated type and detached YamlElement payload; BodyDefinition sealed variants Text, Item, Include, Repeat, Animation; InputDefinition sealed variants Text, Boolean, SingleOption, NumberRange; ActionDefinition built-in variants for navigation/state/submit/sequence/callback/message/sound/page, plus explicit custom-provider payload variant; ButtonDefinition ordinary and preset reference variants; ConditionDefinition typed comparison/existence/composition as supported; ValueSource<T> literal or context reference (validate expected type, no coercion); RefreshDefinition, LayoutDefinition, OptionsDefinition and renderer config. Keep fields and constructor validation aligned with the actual supported schema. Optional primitive defaults must distinguish missing and explicit false/zero when relevant (boxed fields or precise adapter); explicit null policy and missing defaults must be documented. Preserve ordered choices and lists, copy maps/lists defensively, recursively copy mutable YAML only at opaque boundaries; do not claim deep immutability for arbitrary external objects. Source and rendered values must not share mutable collections/items. Source round-trip preserves semantic values and provider payloads, not comments/formatting. No generic `Map<String,Object>` or YamlMapping wrapper as the main schema, no every-field manual reader disguised as record binding.

Canvas source nodes model actual widget-specific fields (Image, Text, Button/IconButton, ItemSlot, Progress, Panel, Checkbox, Tab, Spacer and supported containers); layout containers have typed children, bounds and alignment; resolved layout is a separate immutable result. Preserve current 352x224 scene, existing `captions`, `elements`, `index`, `sprite`, `value`, `visible`, `enabled`, `align`, theme and all supported shorthand/index projections. Normalize old numeric indices at compile/render boundary according to existing dynamic body expansion semantics; do not replace repeat projections with static offsets or silently bind the wrong action. Add stable explicit IDs/references only as additive API where useful. Validate indices, ambiguous field combinations, bounds, overlap and the current supported 9-pixel baseline constraint; do not claim arbitrary Y support. Move `rpg` out of generic CanvasLayout validation into consumer theme registry/capability; a non-RPG theme must compile/render with registered assets, unknown themes fail contextually. Preserve real pack metrics, font and glyph mapping; no visual redesign in Stage 1.

`ViewelGaml` should register source codecs and exact template adapters only. Template adapter delegates to the actual configured engine/compiler (with item/text/action/renderer registry); eliminate current incomplete default compile path on Viewel that lacks these providers. `ViewBundle` becomes data; a compiler resolves fragments/presets, cycle/expansion limits and cross-view refs using typed values without mutating source. One configured compiler for parse, reload and adapter; candidate registry and pack revision publication atomic. Built-in actions must use the same action compiler whether direct, nested submit/sequence or preset. Prefer named `ViewAction<P>` and typed `ActionContext<P>` over raw BiConsumer<ViewSession<P>,Context>; include immutable displayed context, validated InputValues, detached arguments, live authoritative session/state separately. Preserve a concise Java lambda convenience and document migration. Separate action intent (submit vs cancel vs normal) from button index or `readsInputs` heuristic; validation is shared by all renderers. InputValues offers typed access, no null ambiguity; legacy map access if retained is a read-only snapshot. A provider may still receive arbitrary detached YamlElement; provide a typed registration convenience using Gaml/TypeToken so plugin authors can bind their own record payload once. Keep this extension escape hatch; do not impose all third-party schemas on Viewel. No custom type can bypass validation, resource ownership, callback generation checks or action authorization.

Owned-screen updates are an optional Renderer SPI capability. Preserve lambda compatibility for ordinary renderers and handles. Request revisions are single-use and owner-bound, including during deferred input.

### Java conveniences

Keep key factories on the typed key and route computed declarations through the existing dependency ordering. Fixed ViewBuilder items require a snapshot operation at registration and at every render. ViewContent edits snapshot the list and share unchanged elements. Preserve the original constructors and version 1 provider grammar.
