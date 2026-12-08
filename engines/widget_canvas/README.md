# Widget Canvas Core Engine

`engines/widget_canvas/` contains an isolated Java 7 (`-source 7 -target 7`) and Android API 17-compatible Canvas renderer engine with zero imports from `com.veloster.dashboard.{theme,vehicle,view,layout,model}` and zero `clipPath` usage.

## Layout

All 57 engine Java sources under `src/com/veloster/dashboard/engine/canvas/` are organized into 9 categorized packages (0 Java files remain at the root):

- `core/`: `CanvasWidgetEngine`, `WidgetFrame`, `WidgetRenderer`, `WidgetScreenNode`, `WidgetScreenAdapter`
- `material/`: `WidgetMaterial`, `FlatMaterial`, `MaterialSurfaceTokens`, `MaterialAutoMaterial` (M3 tonal elevation 0–5, unclamped shape scale, `outlineVariant` vs emphasized `outline`), `LiquidGlassOptics`, `LiquidGlassMaterial` (H→V→H→V 2-pass separable box blur + `1.12f` vibrancy cache, 2-cubic quartic superellipse squircles, diagonal-vertical frost gradient, concentric inner rim, diagonal specular rim, 2-layer floating drop shadow, cover/stretch viewport transform)
- `style/`: `WidgetStyle`, `GaugeStyle`, `GraphStyle`, `ImageStyle`, `ControlStyle`, `MediaStyle`, `ShiftIndicatorStyle`
- `widget/`: `BoxWidget`, `TextWidget`, `GaugeWidget`, `GraphSample`, `GraphSeries`, `GraphWidget`, `ImageWidget`, `ControlWidget`, `MediaWidget`, `ShiftIndicatorWidget`
- `renderer/`: `ControlActionRouter`, `ControlWidgetRenderer`, `MediaWidgetRenderer`
- `plugins/`: `WidgetPlugin`, `WidgetPluginRegistry`, `WidgetPluginLoader`, and all 8 built-in semantic plugins (`Box`, `Text`, `Gauge`, `Graph`, `Image`, `Control`, `Media`, `ShiftIndicator`)
- `tree/`: immutable `WidgetNode` semantic tree
- `layout/`: deterministic layout helpers (`WidgetLayout`, `WidgetTreeBuilder`)
- `screen/`: `F1WidgetScreen`, `F1WidgetScreenFactory`, `WidgetCanvasAdapter`, `WidgetStudioPreview`, `WidgetCanvasStudioPreview`

`GaugeStyle` selects arc or linear presentation (with `zeroFraction`, `showTicks`/`showNeedle`, and `showText`) without creating a second gauge role.
`GraphSample`, `GraphSeries`, `GraphWidget`, `GraphStyle`, and `GraphWidgetPlugin` provide an isolated time-series slice: samples sort by source timestamp, last input wins on duplicate timestamps, only `normal` finite values render, leading `NaN` X coordinates do not poison axis range calculation, single/isolated valid points render circular markers, and missing/stale/`breakBefore`/gaps `>2000ms` break line continuity. Axis bounds and optional `zeroLineColor` are explicit style inputs. `CanvasWidgetEngine.drawGraph(...)` routes through the built-in registry; `WidgetNode.graph(...)` is dispatched by `drawTree(...)`. This is a renderer contract, not a live telemetry adapter.
`ImageWidgetPlugin` renders `STRETCH`, `CONTAIN`, and `COVER` fit modes plus missing/stale overlays using `BitmapShader` + `drawRoundRect` without `clipPath` (asset decoding lives outside the engine in app `WidgetAssetLoader`).
`MediaWidgetRenderer` reserves badge width dynamically, supports transparent media strip styling, and omits overlapping title/artist text when space is insufficient (extremely narrow containers smaller than badge width alone remain a known boundary case).
`F1WidgetScreenFactory.create(...)` builds a proportional F1 tree from caller-supplied display values and explicit `normal`/`missing`/`stale` status. `DashboardView` and `WidgetStudioPanel` share this factory under `dashboard.widget.f1.factory`.

## Plugin path

`WidgetPluginLoader.loadBuiltIns(engine)` deterministically registers all 8 semantic role plugins in an immutable `WidgetPluginRegistry`. Every plugin explicitly rejects unsupported roles, contains no Java 8 default methods/lambdas/streams, and restores caller `Paint` attributes (`style`, `color`, `strokeWidth`, `textSize`, `textAlign`, `typeface`).

`ControlActionRouter` routes enabled in-bounds actions to a host listener and rejects disabled controls, out-of-bounds points, or absent listeners. App-level adapters across all 14 legacy renderer families connect opt-in behind `WidgetEngineFlags` (`ENGINE_LEGACY` / `ENGINE_WIDGET_CANVAS`, `activeEngine()`, `setEngineMode()`, default OFF) via `WidgetThemeBridge` and `WidgetAssetLoader` outside this directory.

## Verification

Run host verification suites from the repository root (`js/`):

```sh
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tests -p "test_widget_*.py" -v
PYTHONDONTWRITEBYTECODE=1 python3 scripts/test.py
PYTHONDONTWRITEBYTECODE=1 python3 tools/layout_editor.py --export-comparison docs/evidence/widget_canvas/render_comparison
PYTHONDONTWRITEBYTECODE=1 python3 tools/benchmark_widget_canvas.py --quick --output /tmp/bench.json
```

- **Java 7 / API 17 Dry-Run Compile (`scripts/build.py` order):** Verified in two stages with Temurin JDK `17.0.21+9` (`javac -encoding UTF-8 -source 7 -target 7`) against `toolchains/android-sdk/platforms/android-17/android.jar`: stage 1 compiles `compile-stubs/src` (`9` stubs), and stage 2 compiles `130` sources (`69` `apps/dashboard/src` + `4` `shared/src` excluding `UsbDebugControl.java` + `57` `engines/widget_canvas/src`) with 0 errors. `scripts/build.py` and the preview compilers (`tools/js_ui_preview.py`, `tools/layout_editor_preview.py`) include `engines/widget_canvas/src`.
- **Host Limits:** Host unit tests (`35` tests in `test_widget_*.py`, `28` programs in `scripts/test.py`, `62` tests in the 8-module Studio/shell/editor/renderer suite), Studio 6-shot comparison exports (`clock=12:00`), and desktop Java2D benchmark runs are not real Android API 17 Dalvik/ART hardware or vehicle validation. Note also `WidgetThemeBridge` applies default glass blur radii (`14`/`10`) when `surfaceBlur` is omitted on a `glass` surface while honoring explicit `surfaceBlur: 0` as disabled.

## Shapes, interaction and motion

`style/CornerShape.java` defines `ROUND`, `SQUIRCLE`, `CHAMFER_4`, and `CHAMFER_DIAG`; `material/ShapePathBuilder.java` builds their paths and `material/InteractiveMaterial.java` provides material feedback. `core/WidgetMotion.java`, `InteractionFeedback.java`, `WidgetInteractionController.java`, and `WidgetTransitionState.java` manage interaction and transitions. The controller preallocates eight slots, allocates no heap objects in `feedbackFor`, and uses 80 ms press, 180 ms release and 110 ms cancel durations. Material feedback, media hit regions, transition timings, and persisted Reduce Motion are documented in [architecture](../../docs/widget_canvas_architecture.md#모서리입력전환-계약-현재-소스).

API 17 and host Java2D compatibility use four-float `Canvas.drawRect`/`clipRect`, two-argument `Canvas.scale`, and `LinearGradient`. The latest six-shot host synthetic comparison (2026-12-05 06:28 KST) differs by 9,859/384,000 pixels (2.57%) for original, 301,487 (78.51%) for material_auto_cowork, and 316,705 (82.48%) for f1_2. This is not device or live vehicle evidence.
