# Physics API v2 — native offline laboratories

The integrated application contains all thirteen module MVPs named in `00-CORE.md`, plus the original static spring reference. Module-specific specifications permit later extensions; unsupported extensions are omitted from catalogs and stated in help. This contract describes actual code, not proposed classes. Model/schema version and Android API version are separate: JSON remains schema 1; Android minimum remains API 23.

## Boundaries

`ua.naochno.app.physics.core` contains Android-independent immutable scenes, validated property metadata, commands/history, presets, measurements, units, bounded plot buffers and fixed-step timing. `core.ui` contains the native host, camera/touch, renderer/tool interfaces, plotting, local persistence and the integrator-owned registry. Every specialist package owns its solver and session, native UI adapter and tests:

| Package | Lab / UI | Implemented calculation |
| --- | --- | --- |
| circuits | CircuitsLab / CircuitsUi | Explicit pin netlist, MNA DC, independent islands, finite-resistance instruments |
| optics | OpticsLab / OpticsUi | Nearest-hit geometric rays, reflection, Snell/TIR, paraxial lenses, calculated images/screens |
| mechanics | MechanicsLab / MechanicsUi | Substepped translation, contact/friction, impulses, anchored springs |
| fluids | FluidsLab / FluidsUi | Hydrostatic pressure, displacement/buoyancy, communicating vessels, ideal press |
| electrostatics | ElectrostaticsLab / ElectrostaticsUi | 3D point-charge fields in a 2D slice, potential, self-excluded qE, ideal plates |
| magnetism | MagnetismLab / MagnetismUi | Dipole/wire/loop/coil fields, compass, magnetic flux and Faraday EMF |
| thermal | ThermalLab / ThermalUi | Ideal gas/first law, piston constraints, thermostat and two-lump heat exchange |
| waves | WaveLab / WaveUi | Analytic travelling/standing waves, coherent superposition, longitudinal sound |
| gravity | GravityLab / GravityUi | Newtonian N-body velocity Verlet, adaptive substeps and finite-radius collision stop |
| atomic | AtomicLab / AtomicUi | Photoeffect threshold/energy/current model and hydrogen transitions/spectrum |
| nuclear | NuclearLab / NuclearUi | Seeded ensemble decay, analytical mean/activity, charge/nucleon bookkeeping and qualitative fission/fusion examples |
| relativity | RelativityLab / RelativityUi | Lorentz transformations, light-clock worldlines, time dilation/length contraction |
| measurement | MeasurementLab / MeasurementUi | Geometric instrument placement, quantized seeded readings, repeat/error/density tables |

`SpringMeasurementLab` / `SpringRenderer` remain a separate backwards-compatible static reference. Chemistry screens, data and solvers remain independent. Module authors do not edit MainActivity, adjacent engines or the central registry. The integrator owns registry/curriculum changes and reviews core API changes separately.

## Pure model contract

`PhysicsLab`: stable id, Ukrainian title/description/help, catalog, presets, createSession. `createObject(spec,id,x,y)` supplies valid defaults and applicable initial orientation. `metresPerWorldUnit()` sets only display scale: one camera unit is 220 dp at 1×. All scene coordinates still represent physical SI metres; gravity uses 10⁹ m/unit, measurement uses 0.1 m/unit. Schematic apparatus glyph sizes are disclosed separately from physical distance scale.

`ObjectSpec`: typeId, Ukrainian label/category/description, searchable synonyms, symbol, property list and MOVE/ROTATE/DUPLICATE/LOCK capabilities. Unsupported operations are not advertised. `PropertySpec`: NUMBER or BOOLEAN, SI range/default/step, displayed unit/factor, editable flag. The host accepts comma/dot input, rejects nonfinite/out-of-range values without changing the scene and offers compatible SI conversions including affine K/°C and m³/l/ml/cm³. Modules validate integer and cross-property constraints. `LabUi.showProperty` hides internal measurement truths until the explicit verification action.

`SceneObject`: stable object/type IDs, immutable typed property map, x/y in metres and angle in radians; y points down. Numeric values are copied as doubles. Transforms must be finite and |x|,|y| ≤10²⁰ m, bounding otherwise finite-but-overflowing input outside every supported laboratory. Camera conversion normalizes physical values before float conversion and clips far-offscreen drawing coordinates; it does not change model coordinates.

`Scene`: immutable objects, explicit stable endpoint/port connections and module-specific scalar state. Limits: 150 objects / 600 connections at the common layer; modules apply tighter limits. IDs are unique, endpoints exist, all numeric state is finite. Rich solver state is module-owned, not one universal physical model: a circuit netlist, orbital integrator and random ensemble are separate implementations. Time/seed/record state needed for reproducible continuation is included in snapshots.

`SceneCommand.apply(Scene)` produces one atomic edit. `Commands` supplies add, move/rotate, property, duplicate with scale-aware offset, lock/unlock, remove, removeConnection and clear. Object deletion drops all incident links atomically; module hooks clean dependent records/state. Locked objects reject object edits/duplication/deletion. Explicit whole-field clear is confirmed and undoable.

`LabSession`: scene/snapshot, initialSnapshot, apply, open/reset, restore, undo/redo, timeDependent, step, measurements and diagnostics. `BaseLabSession` validates before committing; bounded 100-entry history drops redo after a new edit. `open` establishes a new reset baseline; `reset` restores it and clears history. `restore(baseline,current)` validates both atomically and restores Activity state without synthetic undo entries. `onSceneChanged(previous,current)` invalidates/rebuilds module caches after edits/history/reset/load, never after simulation publication. `publish` validates a timed solver result without adding a command to edit history. Session mutation is UI-thread-owned; asynchronous solvers must compute from immutable snapshots and marshal results back safely.

`Measurement` contains a finite numeric value, Ukrainian label and unit. Readings refresh at most ten times/second. Editable numeric displays also refresh and every edit/rotation fetches the current object instead of a stale pre-simulation snapshot. A number dialog pauses the experiment before opening. Selecting an object does not open the keyboard.

## Native rendering and input

Use `new PhysicsWorkspace(context,lab,labUi,exit)` while developing a module; production obtains a fresh `LabUi` from `PhysicsRegistry`. `LabRenderer.draw` receives Canvas, immutable scene, Projection, selected ID and values toggle. Projection provides SI↔screen conversion, pixelsPerMetre and fixed-size dp labels/hit tolerances. Reuse Paint/Path/arrays; cache expensive static results by dirty scene. Do not calculate a new solver per unchanged frame.

`hitHandle` has priority over object hitTest, then `hitConnection`, then empty field. Object IDs are passed normally; a selected connection is `@connection:<id>`. `LabUi.connectionInspector` may supplement the common endpoint/delete inspector. Mechanical springs, actual U-shaped pipes and heat lines hit-test their drawn paths. Renderers highlight selected links. Connections never arise merely from coordinate proximity.

`LabTool` supplies id/label/input/cancel. DOWN/MOVE/UP carry SI coordinates and an optional handle ID. Consume DOWN to own that gesture, preview without changing the model, and commit one command on UP. CANCEL, a second pointer, changing tools, resetting/loading and detachment cancel pending previews/multi-tap endpoints. Rejected tool edits cancel with a user message instead of crashing the workspace.

Generic drags are transient until UP; trash drop is one undoable deletion. Empty drag pans. Pinch preserves focus, clamps 0.5–3× and suppresses trailing single-finger drags. Quick-scale double-tap is disabled so rapid component taps do not steal a subsequent pinch. Mouse wheel zooms; mouse/stylus use the ordinary single-pointer route. `snapMetres` enables optional module snapping (circuits: 0.05 m), and `rotationStepRadians` supplies applicable rotation (circuits: 90°). Starting an object/tool edit pauses a timed experiment.

The host supplies searchable horizontal category tabs, tap-to-vacant-center / long-press drop, selection, inspector, units, rotation/duplicate/lock/delete, undo/redo, presets/help, display options, timing and graphs. Numeric input and geometry edits are validated. A closable inspector overlays narrow landscape screens. Toolbar tools scroll horizontally instead of overflowing. Back closes open panels before returning to the subject or topic list.

MainActivity opens the shared physics workspace from both the sandbox and eligible topics. `UnifiedLab` namespaces each module's object types and presets; `UnifiedSession` advances their own solvers and stores module state separately. `CircuitBridge` projects optical bulbs into DC circuits and `ElectricLight` provides optical sources driven by electrical power. `MechanicalAttachments` links a spring or body to an object from another module; suspended devices use a 1 kg point body, rigid attachments do not add mass. Other physical couplings are not automatically simulated. `PhysicsCurriculum` maps official physics topics in grades 7–11 to the available content without changing names or ordering.

## Time, plots and overlays

`FixedStepClock`: dt=1/120 s, maximum 12 steps/frame, bounded catch-up and monotonic elapsed time. Host speed is 0.25×/1×/2×, plus an explicit single step. Backgrounding/detachment pauses and requires explicit restart. Static calculations have no fake play action. Timed availability can change with scene contents (e.g. decay ensembles versus static nuclear bookkeeping).

Modules publish only supported `DisplayOption`s and apply them via setDisplayOption. Generic grid/values are separate. Colour-coded fields/rays/radiation have symbols, arrows or captions, not colour-only semantics. `PlotSpec` declares title and axes/units; plotValue supplies y and plotXValue supplies the actual x (default seconds, thermal p(V) uses volume, gravity uses physical time). Bounded 600-sample buffers retain gaps for invalid/unavailable samples, adapt finite axes and support nonmonotonic XY paths. Graphs are closable compact overlays; editing/stepping/running records appropriate samples. Plot history and camera position are not a replacement for model snapshot state.

## Persistence

`SceneJson` uses org.json at the Android boundary; pure solvers have no Android imports. Schema-1 envelope:

```json
{"version":1,"lab":"circuits","objects":[{"id":"R1","type":"resistor","x":1,"y":0.5,"angle":0,"locked":false,"properties":{"resistance":100}}],"connections":[],"state":{}}
```

Connections contain id/from/fromPort/to/toPort. Decoder rejects wrong version/lab, input >1,000,000 characters, invalid types/transforms, duplicate IDs and dangling links; session validation then rejects unsupported objects/physical state before replacement. Each module has round-trip/continuation and reset checks.

The local library stores up to 30 named scenes per workspace. Overwrite/load/delete require their concrete confirmations. The unified workspace can open older laboratory-specific saves and converts their objects and state to the shared scene; the original saves remain available. Activity restoration retains scene, exact reset baseline, preset metadata, query/category, speed and overlay preferences; no old edit history is manufactured. User-loaded scenes become their own reset baseline. File export/import and further schema migrations are future additions, not displayed as working buttons.

## Verification and limits

JDK17, SDK35 / Build Tools35.0.0:

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug connectedDebugAndroidTest
```

Pure tests include original chemistry/curriculum/camera regressions, each solver's physical cases and all registered preset edit/reset/JSON continuation. Native API23 tests attach/render/select all presets, exercise gestures/ports/history/inspector state, simulate mouse/stylus and export screenshots. Physical whiteboard hardware has not been available; simulated events do not certify a particular device.

See [completion and model boundaries](physics/COMPLETION.md), [motion/fluid/gravity/thermal limits](physics/MOTION_MODULES.md), [measurement](physics/MEASUREMENT.md), and the per-module help. Later expansions such as general rotational mechanisms, CFD, nonlinear/transient circuits, wave diffraction solvers, arbitrary conductor boundary solving, phase changes and universal quantum mechanics are intentionally not claimed.
