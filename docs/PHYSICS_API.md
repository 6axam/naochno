# Physics API v1 — shared host and static reference laboratory

Branch: `physics/core`. This is the first stage from `00-CORE.md`: a native shared host, a pure Java contract, and one working reference laboratory. It does **not** implement the circuits, optics, mechanics, fluids, or remaining specialist engines. Only registered, working laboratories appear in navigation.

## Boundaries and ownership

- `ua.naochno.app.physics.core`: Android-independent immutable scene data, module/session contracts, commands, history, presets, measurements, curriculum mapping, fixed-step clock.
- `ua.naochno.app.physics.core.ui`: native shared workspace, camera/touch handling, Android renderer/tool/UI interfaces, JSON persistence and integrator-owned `PhysicsRegistry`.
- `ua.naochno.app.physics.measurement`: `SpringMeasurementLab` and `SpringRenderer`, a deliberately small static Hooke-law reference. This is not the complete measurement or mechanics module.
- `MainActivity`: integration/navigation only. Existing chemistry screens and solvers are unchanged. `SandboxViewport` is now public; physics converts metres to camera world pixels in one `Projection`, chemistry retains its original pixel-based camera.

Future module authors own their package, pure model, renderer, tools, presets and tests. Register the module and add curriculum mappings through an integrator-reviewed change. Do not modify adjacent engines or duplicate the camera. New engines must branch from the merged core, not guess at an unpublished UI contract.

## Pure Java contract

`PhysicsLab` declares `id`, Ukrainian `title`, `description`, `help`, `catalog`, `presets`, `createSession`. Each workspace gets its own `LabSession`; catalogs and presets are metadata, not mutable shared simulation state.

`ObjectSpec` declares a stable `typeId`, Ukrainian label/category/description, symbol, search synonyms, properties, and MOVE/ROTATE/DUPLICATE/LOCK capabilities. The host shows applicable object actions. IDs are schema keys; changing translated labels must not change IDs.

`PropertySpec` supports NUMBER and BOOLEAN. Numeric ranges, defaults and steps use SI. `displayFactor` converts SI to the display unit: extension in metres has factor 100 and unit `см`. `parseDisplay` accepts comma or dot, then validates range and finiteness. Read-only numeric properties are not editable. A module with more elaborate state owns its validation and optional custom inspector section; strings/enums are not generic property types in v1.

`SceneObject` is immutable: stable ID/type, x/y in metres, angle in radians, locked flag, typed property map. The scene y axis points down, matching Canvas; engines with upward-positive physical coordinates must explicitly convert. Number properties are copied as immutable doubles. Transform coordinates are limited to ±10,000 m and must be finite.

`Scene` contains immutable objects, identified endpoint/port connections and module-specific scalar state. It enforces unique object/connection IDs, valid connection endpoints, finite state and limits of 150 objects / 600 connections. Connection topology, particles, meshes and solver internals are **not** unified into one physical model. Richer module state needs a separately reviewed schema extension rather than encoding a solver in generic scene properties.

`SceneCommand.apply(Scene)` returns the next immutable scene. `Commands` provides add, move/rotate, property edit, duplicate, lock/unlock, remove and clear. Removing one object drops all its incident connections atomically. Locked objects reject object edits, duplication and deletion; explicit whole-scene clearing is permitted after confirmation. Module-specific compound commands can implement `SceneCommand`.

`LabSession` exposes scene/snapshot, apply, open/reset, undo/redo, time dependence, step, measurements and diagnostics. `BaseLabSession` validates before committing, stores at most 100 edit snapshots, clears redo after new edits and leaves history/model unchanged after rejected commands. `open(scene)` validates and establishes the new reset baseline. `reset()` restores that baseline and clears history. `initialSnapshot()` exposes the immutable reset baseline; `restore(baseline, current)` validates both snapshots atomically and restores Activity state without adding synthetic history entries. A preset scene stays immutable and fully editable through commands. `snapshot()` is safe to retain. `publish(scene)` lets timed subclasses publish a validated simulation result without adding an edit to history. Session mutation is UI-thread-owned; worker solvers must compute from immutable snapshots and marshal validated results back to that thread.

`Measurement` is a finite numeric value with a Ukrainian label and a unit. The inspector displays measurements read-only and refreshes timed readings at most ten times per second. Diagnostics are module-owned strings shown when the inspector is rebuilt.

## Android UI contract

Use `new PhysicsWorkspace(context, lab, labUi, exit)` for an unregistered module during development. Production uses the integrator-owned registry constructor.

`LabUi` creates a renderer and optionally provides stateful tools and a custom inspector section. It is created per workspace; tool instances are retained for that workspace. The custom inspector receives the session, selected object and a `changed` callback. Apply a validated command, then call `changed`; do not edit immutable objects or open the keyboard on selection.

`LabRenderer.draw` receives Canvas, scene, projection, selected ID and the label toggle. Draw geometry using `Projection.x/y/pixelsPerMetre`; use `Projection.dp` for fixed-size screen labels, outlines and hit tolerances. Cache Paint/Path/formatting outside hot drawing. `hitTest` returns an object ID or null; search front-to-back when objects overlap. Selection handles and port rendering are module-owned within draw.

`hitHandle` optionally returns a tool ID and handle/port ID. Input priority is handle → active module tool → object → empty field. A `LabTool` supplies id, label, input and cancellation. Input contains DOWN/MOVE/UP, world metres and an optional handle ID. Return true on DOWN to consume the gesture. Tool previews belong to the renderer/tool adapter; commit exactly one command on UP. `cancel` must discard the preview without editing the model. A second pointer cancels the tool and activates the camera gesture. V1 supplies explicit built-in selection and pan tools; advanced tools come from their modules.

Generic object drags are transient previews until UP. CANCEL and pinch discard previews. Dropping on the trash removes the object and dependent connections with one undo entry. Pinch retains its focal point and clamps camera zoom to 0.5–3×. Empty-space drag pans; cancelled single-pointer pan restores its initial camera position. Mouse/stylus use the same single-pointer path. Multi-pointer gestures remain suppressed until all pointers lift, preventing a trailing drag.

The host supplies searchable categorized drawer, tap/long-press drop, selection, inspector, validated numeric dialogs with ± steps, rotation, duplication, lock, delete, undo/redo, preset guidance, help, display toggles, reset, and local scene storage. Back closes drawer/inspector before leaving. Search/category survive drawer closing and Activity state restoration. The inspector is a closable right overlay with scrollable controls on narrow landscape devices. The available module list currently has one card; an adaptive multi-card grid can be added as more modules land.

## Time and lifecycle

Static sessions return `timeDependent() == false`: edits trigger immediate recomputation through the model and there is no fake play button.

Timed sessions use `FixedStepClock`: dt = 1/120 s, at most 12 steps per frame, bounded elapsed input and no catch-up after pausing. `step` must implement a suitable solver and reject non-finite state. The host uses monotonic time, stops on detach and `MainActivity.onPause`, and requires explicit restart after backgrounding. Heavy solvers should work outside rendering, using immutable snapshots as described above. The reference spring has no dynamics.

## Persistence and restoration

`SceneJson` is an Android-bound serializer using `org.json`; the physical model has no Android imports. Envelope:

```json
{
  "version": 1,
  "lab": "spring-measurement",
  "objects": [{
    "id": "spring-1", "type": "spring", "x": 0.4, "y": 0.65,
    "angle": 0, "locked": false,
    "properties": {"k": 100, "extension": 0.1}
  }],
  "connections": [],
  "state": {}
}
```

Connections use `id/from/fromPort/to/toPort`. Parsing rejects mismatched version/lab, oversized input (>1,000,000 characters), invalid transforms/property types, duplicate IDs and dangling endpoints. After parsing, `session.open` must perform module validation before replacing the current scene. Parsing alone does not authorize unknown object types or physical ranges.

The first UI offers one local saved slot per laboratory, stored offline in app preferences. Loading asks before replacing the current experiment. Saving replaces that lab's slot. Scene names, file import/export and migrations are not implemented. Activity saved state retains scene, reset baseline, active preset and drawer search/category; it restores the exact reset baseline but does not retain edit history or camera position. User-loaded scenes become their own reset baseline.

## Reference experiment and limitations

`Пружина та сила`: F = k·Δℓ for an ideal linear spring. k = 1…1000 N/m, Δℓ = 0…0.5 m, displayed as 0…50 cm. Both are imposed inputs; the app does not solve force equilibrium, gravity, spring oscillation, plasticity or arbitrary mechanics. Rotation and translation affect layout only, not force magnitude. Three presets compare extension, stiffness and zero extension; each has three steps and an expected relationship.

The separate `PhysicsCurriculum` maps only the two relevant grade-7 topics to this reference lab. Official topic titles/order remain untouched. Unimplemented labs and lessons are not presented as complete. Initial free experiments are empty; add an object from the catalog or select a preset.

## Validation

Use JDK 17 and SDK Platform 35 / Build Tools 35.0.0:

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug connectedDebugAndroidTest
```

`PhysicsCoreTest` covers Hooke's law, SI/display conversion, invalid edits/load atomicity, undo/redo/reset, duplicate/lock/delete, dependent links, schema round trips/rejection, immutable snapshots, presets and bounded frame-independent clock stepping. Existing chemistry/curriculum/camera tests remain part of the unit suite.

`PhysicsTouchTest` exercises API-23 MotionEvents: atomic drag, cancel, pinch during drag, pan cancellation, locked-object trash protection, trash undo, inspector Back handling and Activity scene restoration. Run on an emulator or device. This does not replace physical-device checks of mouse/stylus, simultaneous fingers, keyboard locales and interactive-whiteboard touch hardware.

Verified on 2026-12-10: debug APK built with JDK 17; 44 unit tests and 6 connected tests passed on Android 6.0/API 23 (1080×1920 device in landscape, density 420). Lint completed with 0 errors and 28 warnings, including existing app warnings and code-only View/i18n/RTL warnings. The original API-27-only theme attribute was moved to a qualified resource. Native navigation, spring inspector, save → clear → load, and the existing chemistry catalog/add/drag were also exercised through the emulator UI. No physical whiteboard, mouse or stylus was available.

![Spring reference experiment on Android 6](screenshots/physics-spring-api23.png)
