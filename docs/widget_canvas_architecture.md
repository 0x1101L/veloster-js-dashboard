# Widget Canvas 구조·통합 및 호스트 증거

이 문서는 VJDP-20의 진행 중인 구현과 추후 오류 수정에 필요한 경로를 기록한다. 기존 앱 14개 renderer family(호출부 `OverviewRenderer` 포함 15개)는 `WidgetEngineFlags` 기본 OFF로 보존되며 dirty 작업도 유지한다. 이 문서의 호스트 증거 및 JDK 17 Java 7 / API 17 드라이런 컴파일 결과는 실제 Android API 17 기기·차량 실행을 입증하지 않으며, 실기기·실차 검증은 나중에 사용자가 수행한다.

## 책임과 구조

앱은 실제 데이터·상태·명령·자산을 소유하고, Studio는 편집 상태와 합성 입력을 소유한다. 엔진은 명시적으로 받은 트리·frame·스타일을 그린다. 기존 화면별 역할·마이그레이션 상태·미완료 범위는 `docs/widget_renderer_inventory.md`가 정본 대응표다. 같은 의미의 역할은 공통 위젯과 스타일로 통합하고, 다른 동작만 별도 역할로 둔다.

- `engines/widget_canvas/src/com/veloster/dashboard/engine/canvas/` 9개 분류 패키지(`core`, `material`, `style`, `widget`, `renderer`, `plugins`, `tree`, `layout`, `screen`, 총 57개 Java 파일; 루트 직속 Java 0건, 기존 `shared/src/com/veloster/dashboard/widget/` 제거): `core/CanvasWidgetEngine.java`가 트리를 순회하고 `plugins/` 8개 시맨틱 위젯 plugin에 렌더를 위임한다. `tree/WidgetNode.java`는 불변 semantic tree, `style/`의 `WidgetStyle`/`GaugeStyle`/`GraphStyle`/`ImageStyle`/`ControlStyle`/`MediaStyle`/`ShiftIndicatorStyle`은 역할별 스타일을 표현한다. `engines/widget_canvas/src/` 내 `com.veloster.dashboard.(theme|vehicle|view|layout|model)` import 및 `clipPath`는 0건이다.
- `plugins/WidgetPluginLoader.java`가 `box`, `text`, `gauge`, `graph`, `image`, `control`, `media`, `shift_indicator` builtin 8종을 결정적으로 등록하고 `plugins/WidgetPluginRegistry.java`가 ID를 관리한다. 동적 검색·APK plugin 로딩이 아니다.
- `material/` Co-Engine(`FlatMaterial`, `MaterialSurfaceTokens`, `MaterialAutoMaterial`, `LiquidGlassOptics`, `LiquidGlassMaterial`)을 주입한다:
  - `MaterialSurfaceTokens`/`MaterialAutoMaterial`: Material Design 3 dark surface tonal elevation(`WidgetThemeBridge.materialElevation`으로 `DATA_CARD` = 1, `PANEL`/`SETTINGS_GROUP` = 2, `MEDIA_CONTAINER`/`GEAR_CARD` = 3, `NAVIGATION_DOCK`/버튼 = 4 배정), 고정 비-Material 흰색 내부 반사선 제거, 컴포넌트 크기에 맞는 shape scale 정규화(`clampShapeRadius`), 일반 컨테이너 `outlineVariantColor`(tonal surface 쪽 45% 완화 또는 neutral fallback) vs 강조/선택 상태(`strokeOverride == theme.accent`) crisp `outline` 분리.
  - `LiquidGlassOptics`/`LiquidGlassMaterial`: 4-entry LRU 다중 반경 캐시 기반 행별 다운스케일 **2-pass separable box blur**(H→V→H→V) 및 캐시 생성 시 `1.12f` vibrancy 보정, 2-cubic 초타원(quartic superellipse) squircle 모서리, 대각선-수직 혼합 frost `LinearGradient`(`(x,y)` → `(x+0.65w, y+h)`), 동심원 내부 림 + 대각선 스페큘러 하이라이트, 2단 soft drop shadow(`y+2px` α 0.55 + `y+4px` α 0.45), 사진용 cover-fit 및 합성 배경용 stretch viewport 행렬을 `clipPath` 없이 `BitmapShader`+`drawPath`/`drawRoundRect`로 그린다. `WidgetThemeBridge`는 `ThemeSpec.hasExplicitBlur`로 명시적 `surfaceBlur: 0`을 존중하고, `glass` 표면에서 해당 키가 생략된 경우(`f1_2` 등)에만 기본 블러 반경(`NAVIGATION_DOCK`/`MEDIA_CONTAINER`/`PANEL`/`SETTINGS_GROUP` = 14, 카드·버튼 = 10; `blurLevel=3`·`Reduce Transparency` 시 0)을 적용한다.
- `apps/dashboard/src/main/java/com/veloster/dashboard/view/widget/` 경계: `WidgetEngineFlags`(master `dashboard.widget.engine` + `ENGINE_LEGACY`/`ENGINE_WIDGET_CANVAS`/`activeEngine()`/`setEngineMode()` + 10개 세부 플래그, 기본 OFF), `WidgetAssetLoader`(PNG/JPEG/file 디코딩 + SHA-256/길이/`maxDim` 캐시 키), `WidgetThemeBridge`(엔진/`Paint` 캐시, 역할별 elevation/explicit blur/outline 분기, `blurredFlatMaterial`, 활성 `ThemeResources` 사용자 선택 배경/그라데이션 합성 캐시, `ThreadLocal` `pushViewport`/`popViewport` 스택, `ControlActionRouter` 콜백 라우팅 경계).
- `screen/F1WidgetScreen.java` / `screen/F1WidgetScreenFactory.java`는 샘플 화면 tree, `renderer/`·`core/WidgetRenderer.java`와 `screen/WidgetCanvasAdapter.java`는 frame/tree와 엔진을 잇는다.
- 확인된 구조·시각 차이 메모: (1) 사진 배경 경로는 `ThemeResources.background()` 비트맵을 직접 블러 샘플링해 legacy의 배경색+그라데이션+scanline 합성 결과와 다를 수 있고, (2) `PitRenderer`/`JsPitRenderer` 상단 메뉴 `box()`는 `pushViewport` 이전 좌표계에서 호출되며, (3) `SettingsPageRenderer.java`의 색상 wallpaper 미리보기는 legacy `wallpaperSurface`+`clipRoundRect` 경로를 유지하고 있고, (4) `MediaWidgetRenderer`는 극소 폭에서 배지 자체가 폭을 넘길 수 있는 경계 사례가 남아 있으며.

## Frame과 상태

`core/WidgetFrame.java`와 `DashboardView.java`의 합성 F1 preview 경로는 크기, 캡처·현재 시각, RPM(잘못된 문자열 safe `0f` fallback 포함)과 상태, 2000ms freshness 기준을 공유한다. 명시적 missing은 missing으로 남고 유효하지 않거나 오래된 나머지 입력은 stale로 나타낸다. 14개 production renderer family도 opt-in 시 각 adapter에서 `normal`/`missing`/`stale` 상태를 전달하나 전 신호·전 테마 상태 매트릭스 parity는 아직 미완료다.

## 앱과 Studio의 진입·컴파일

- `apps/dashboard/src/main/java/com/veloster/dashboard/view/DashboardView.java`의 `dashboard.widget.preview` / `dashboard.widget.f1.factory` opt-in은 합성 F1 preview(`#10151c` 배경)를 선택하고, 각 화면 renderer의 opt-in 플래그는 `WidgetEngineFlags`가 제어한다. 기본 기존 renderer 경로와 자산·설정은 100% 보존된다.
- Studio 실행 연결은 `tools/layout_editor.py` → `tools/layout_editor_host.py` → `tools/dashboard_runtime.py` → `tools/LayoutEditorUi.java`다.
  - `--engine legacy` / `--engine widget_canvas` CLI 및 Studio 상단 `엔진` 콤보(`기존 엔진` / `새 엔진`)로 렌더 시작 전·실행 중 `WidgetEngineFlags.setEngineMode(...)`를 전환하고 Studio 환경설정에 저장한다.
  - `python3 tools/layout_editor.py --export-comparison <dir>` CLI 및 Studio **보기 옵션** → `렌더 비교 캡처 (6장)...` 메뉴로 `legacy` × `widget_canvas` × (`original`, `material_auto_cowork`, `f1_2`) 6장(`800×480`, `clock=12:00` 고정) 및 `comparison_manifest.json`을 생성한다.
  - `screen/WidgetStudioPreview.java` / `screen/WidgetCanvasStudioPreview.java` / `tools/WidgetStudioPanel.java`는 `Material`(`Flat`, `MaterialAuto`, `LiquidGlass`) × `Gauge`(`Arc`, `Linear`) × `Screen` 조합 선택기와 RPM 슬라이더를 제공한다.
- 빌드 및 preview 컴파일 배선: `scripts/build.py`(dashboard 빌드 시 `engines/widget_canvas/src` 및 `apps/dashboard/src` 포함), `tools/js_ui_preview.py`, `tools/layout_editor_preview.py`(단독 `from layout_editor_runtime import run` 호출 지원 포함) 모두 연결되었고 `tests/test_widget_build_wiring.py`·`tests/test_layout_editor.py`·`tests/test_layout_editor_engine_switch.py`로 검증한다.
- Java 7 / Android API 17 드라이런 컴파일 확인 (`scripts/build.py` 수집 규칙 기준): `toolchains/jdk-17.0.21+9`의 `javac -source 7 -target 7`과 `toolchains/android-sdk/platforms/android-17/android.jar`로 1단계 `compile-stubs/src`(9개 stub)를 컴파일한 뒤, 2단계 `apps/dashboard/src`(69개) + `shared/src`(`UsbDebugControl.java` 제외 4개) + `engines/widget_canvas/src`(57개) 총 130개 Java 소스를 임시 디렉터리에 에러 0건으로 컴파일하고 임시 디렉터리를 정리했다(APK 빌드·서명·설치는 미실행).

## 호스트 검증·비교 캡처·벤치마크 증거

1. `tests/test_widget_renderer.py` + `tests/test_dashboard_runtime.py`: `DashboardView` preview와 `WidgetStudioPanel` `800×480`(`#10151c`)에서 6개 RPM/상태 조합 `raw=0, normalized=0` 픽셀 일치(`docs/evidence/widget_canvas/dashboard-studio-parity-verified.txt`) 및 Studio 36개 조합·144개 단일 축 픽셀 차이 >0(`docs/evidence/widget_canvas/studio_panel_verification.json`, `headless-host-swing`)을 기존 베이스라인으로 확인했다(실행 중 GUI 창 캡처는 미실행).
2. 통합 호스트 테스트 통과 기록 (`2026-12-05 15:27 KST`):
   - `python3 scripts/generate_translations.py --check` → PASS
   - `PYTHONDONTWRITEBYTECODE=1 python3 scripts/test.py` → 28개 합성 호스트 테스트 프로그램 PASS
   - `PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tests -p "test_widget_*.py" -v` → **37 tests in 86.929s OK** (`test_surface_and_glass_contract`의 Original `CHAMFER_DIAG`/번들 `f1_2` 블러·omitted `10`/`14` vs 명시 `surfaceBlur: 0` 미동작·양수 `8` 보존·`material_auto_cowork` tonal elevation & `outlineVariant`/`outline` 분리·9개 패키지 구조 검사, `test_widget_chamfer_and_motion.py`의 4-코너 `chamferCorners`·`fills.settingsRow`·설정 `< 돌아가기` 버튼·입력/전환/Reduce Motion 포함)
   - `PYTHONDONTWRITEBYTECODE=1 python3 -m unittest tests.test_layout_editor tests.test_layout_editor_ui tests.test_layout_editor_engine_switch tests.test_dashboard_runtime tests.test_theme_v3_shell tests.test_theme_v3_migration tests.test_f1_media_bar tests.test_display_options tests.test_widget_chamfer_and_motion -v` → **64 tests in 191.446s OK**
   - `PYTHONDONTWRITEBYTECODE=1 python3 tools/layout_editor_preview.py --check` → PASS (`Images: 1160`)
3. Studio 6장 비교 캡처 유저 검증 게이트 산출물 (`docs/evidence/widget_canvas/render_comparison/comparison_manifest.json`, `2026-12-05T15:27:46.573359+09:00`):
   - 파라미터: `vehicle=js`, `page=overview`, `state=received`, `lang=ko`, `clock=12:00`, `800×480`
   - 픽셀 차이 (`total=384,000`): `original` `2,294` (`0.60%`), `material_auto_cowork` `301,487` (`78.51%`), `f1_2` `316,705` (`82.48%`)
   - 상세 설계 규격: [material_liquid_glass_coengine_design.md](material_liquid_glass_coengine_design.md) · 검증 체크리스트: [@memory/20_documents/verification_template.md](../@memory/20_documents/verification_template.md)
4. 동일 조건 호스트 벤치마크 베이스라인(`tools/benchmark_widget_canvas.py`, `docs/evidence/widget_canvas/performance_benchmark.json`, `2026-12-05T01:28:20.870802+09:00` 측정, co-engine 시각 폴리시 전 기준):
   - `800×480` / `1920×720` × `pd`/`js` × 9개 page(`pit`은 overview 포함 셸, PD `diagnostics`는 JS 대용) × 3종 재질, 엔진별 워밍업 8프레임·측정 16프레임 총 288개 사례 측정(`test_widget_benchmark.py` 2건 OK).
   - 각 사례는 전체 프레임과 콘텐츠 하위 렌더러(`contentTarget`)의 `ThemeSurface.blurShaders`/`LiquidGlassMaterial.cache` 점유를 기록한다. **주의:** `*_blur_executed`는 측정 뒤 **캐시 점유 여부**를 관측할 뿐, warm 프레임에서 블러 필터를 매 프레임 재계산했다는 뜻이나 양쪽 필터 연산량·픽셀 결과 동등성을 입증하지 않는다.
   - `liquid_glass` 중 legacy `gauge`/`graph`/`performance`/`diagnostics`는 하위 렌더러가 `backdrop()` 초기화 없는 사설 `ThemeSurface`를 보유해 콘텐츠 블러가 비대칭(`(True, True, False, True)`)으로 실행되므로 32개 사례를 `asymmetric_blur_cells`로 분리했다.
   - 양쪽 조건이 동등한 셀만 집계한 `equivalent_condition_summary`(데스크톱 Java2D 평균의 평균, Android 기기 성능 아님):
     - `flat warm` (36셀, 전 9페이지): legacy `6.183730 ms` (138,256 B) vs shared `6.192139 ms` (143,402 B)
     - `material_auto warm` (36셀, 전 9페이지): legacy `5.997745 ms` (141,563 B) vs shared `6.656073 ms` (145,221 B)
     - `liquid_glass cold` (20셀: `cluster`, `media`, `overview`, `pit`, `settings`): legacy `16.565434 ms` (1,201,116 B) vs shared `15.539641 ms` (1,444,225 B)
     - `liquid_glass warm` (20셀: `cluster`, `media`, `overview`, `pit`, `settings`): legacy `12.698426 ms` (319,512 B) vs shared `11.221533 ms` (177,876 B)
5. Advisor 감사 경과: 구조·컴파일 재감사 #3(`01:31 KST`) `PASS WITH MINOR NOTES` 이후 co-engine/Studio 감사 Audit #1·#2 지적(`f1_2` 블러, `run` import, 명시적 `surfaceBlur: 0` 회귀 등)을 수정·검증했으며, 독립 Advisor Re-Audit #3(`codex / gpt-6.1-terra`, `high`; `gpt-6.2-sol`은 ChatGPT 연동 Codex 계정 미지원으로 대체)에서 **`PASS WITH MINOR NOTES`**(Critical 0, High 0, Medium 0; Low 2건 중 [theme_engine_v3.md](theme_engine_v3.md#L58) 배경 블러 경로 설명 보완 완료, 이후 직접 `ThemeSpec` 및 JSON `ThemeCatalog` 로딩 경로의 명시적 0 테스트가 추가됨) 판정을 받았다.

## 남은 수용 기준 (VJDP-20 / VJDP-21 / VJDP-15 최종 종료 전)

- Studio 6장 비교 스크린샷 유저 육안 검수·승인(`original` 모서리 차이, `material_auto_cowork` tonal hierarchy, `f1_2` 블러/squircle/dock 확인).
- 비적응 `drawCluster`·12슬롯/경고·위험 상태·설정 전 화면·전 테마 상태 매트릭스 및 `benchmark_widget_canvas.py` 최신 co-engine 기준 재측정.
- 실행 중인 Studio GUI 캡처 검증, signed Trial APK 빌드, API 17 Android 실기기·터치·폰트·실제 성능 및 실차 검증 (OEM 시스템·펌웨어 수정이나 임의 CAN/ECU 송신 금지).

## 모서리·입력·전환 계약 (현재 소스)

`style/CornerShape.java`는 `ROUND`, `SQUIRCLE`, `CHAMFER_4`, `CHAMFER_DIAG`와 4비트 코너 마스크(`TOP_LEFT=1`, `TOP_RIGHT=2`, `BOTTOM_RIGHT=4`, `BOTTOM_LEFT=8`, `ALL_CORNERS=15`, `DIAG_CORNERS=TOP_RIGHT|BOTTOM_LEFT`, `defaultMask`)를 정의한다. `style/WidgetStyle.java`는 `cornerMask`와 `effectiveCornerMask()`를 제공하며 `material/ShapePathBuilder.java`가 16가지 절삭 조합을 세 Material(`FlatMaterial`, `MaterialAutoMaterial`, `LiquidGlassMaterial`)에 공통 적용한다. Studio(`tools/LayoutEditorUi.java`) 및 스키마(`theme/schema/components.schema.json`)는 `material`과 9개 `surfaceMaterials` 역할에서 `chamferCorners` 네 방향 독립 토글과 `fills.settingsRow`/`fills.settingsRowSelected`를 편집·상속한다.

Original의 `theme.cutPanels && m.legacy()`는 `CHAMFER_DIAG`(오른쪽 위 + 왼쪽 아래 대각 절삭)으로 매핑되며, `WidgetThemeBridge.boxStyle`은 legacy 1px 이하 반경에서 12px 절삭을 사용한다. `OverviewCardRenderer.frame`의 53×2 상단 강조선은 `effectiveCornerMask()`에 `TOP_LEFT`가 포함될 때만 `x + cut`으로 이동하고(`CHAMFER_4`), `Original`(`CHAMFER_DIAG`)처럼 왼쪽 위가 절삭되지 않으면 `x`에 맞춰 시작한다. 호스트 Java2D 대역과 API 17 호환을 위해 `Canvas.drawRect`/`clipRect`는 float 4개, `Canvas.scale`은 인자 2개를 사용하며 `LinearGradient`를 사용한다.

`WidgetInteractionController`는 사전 할당 슬롯 8개를 사용하고 `feedbackFor`에서 힙 할당을 하지 않는다. press 80ms, release 180ms, cancel 110ms이며 `nav.`, `media.footer.`, `media.side.`, `settings.back`, `settings.apply`, `settings.preview`, `settings.row.`, `overview.card.`, `gauge.toggle`, `gauge.card.`, `graph.time.`, `graph.card.`에 적용된다. 설정 페이지(`SettingsPageRenderer`)는 행 제어 호출(`widgetControl`)을 유지한 채 테마의 `fills.settingsRow`(번들 7종 `#00000000`)로 투명/단색 여부를 제어하고, 상단 액션 버튼(`< 돌아가기`, `적용`/`복원`, `테마 기본값`, `미리보기`)의 터치 박스(`120×40`)는 유지하되 시각 컨테이너만 텍스트 길이에 맞춘 `height ≤ 32px` 크기와 `SurfaceRole.CONTROL_BUTTON` 스타일로 그린다. Material은 tonal state layer와 ripple, Liquid Glass는 press tint와 specular 강화, Flat은 press highlight를 그린다. 해당 위젯 엔진 경로의 피드백이다.

`WidgetTransitionState`는 비와이드 미디어 패널을 가로로, 푸터를 아래로 220ms 이동한다. 첫 프레임과 Reduce Motion에서는 즉시 이동하며 API 17/Java2D 대역 범위에서 `saveLayerAlpha` 페이드는 사용하지 않는다. 탐색 강조는 전환 중 180ms 이동하고 게이지 막대·호는 32개 슬롯에서 95ms 시정수로 감쇠하며 숫자는 즉시 표시한다. 페이지 밖 슬롯은 400ms 뒤 활성 판정에서 빠진다. F1 shift LED는 즉시 켜지고 70ms에 꺼진다. `DashboardView.run()`은 애니메이션 등 활성 시 16ms, 안정 시 100ms 또는 그래프 화면 250ms 간격이다.

푸터 `MediaBar.footerToggleBounds`는 앨범아트부터 컨트롤 표시 시 `PREVIOUS.x`, 숨김 시 띠 오른쪽까지 터치 영역을 넓히지만 배치용 `DashboardPage.Content.footer(2)`는 48px를 유지한다. `DashboardView`의 `footerVisible` 판정은 `!media &&`로 보호한다. 비와이드 사이드 미디어의 앨범아트 `TOGGLE`은 패널을 닫아 푸터를 복원한다. `UI 설정`의 네 번째 섹션 `모션` → `애니메이션 줄이기`는 `SettingsPageRenderer.REDUCE_MOTION = 42`이며 `ThemeSettingsStore.reduceMotion()` / `saveReduceMotion(boolean)`으로 저장하고 `ko.json`, `en.json`, `UiText.java`에서 번역한다.

UI 상호작용·전환 시계는 차량·미디어 신선도 시계(`SystemClock.elapsedRealtime()`)와 분리된 `SystemClock.uptimeMillis()`를 사용한다. `DashboardView.onDraw`는 `setAnimationTime(uiNow)`(1회성, 미설정 시 `now` 폴백)로 `PitRenderer`·`JsPitRenderer`에 `uiNow`를 전달하고 `hasActiveUiMotion()`으로 16ms 구동 여부를 판정한다. 데스크톱 호스트(`tools/dashboard_runtime.py`)는 GUI 모드에서만 `SystemClock.liveUiClock = true`와 16ms 적응형 Swing 타이머를 활성화해 텔레메트리 픽스처(`now = 2000`) 만료나 헤드리스 결정성을 해치지 않으면서 독 클릭·패널 전환을 갱신하며, `WidgetInteractionController`·`WidgetTransitionState`는 시간 역행(`now < start`) 시 즉시 만료/스냅한다. 비와이드 미디어 열기/닫기 중에는 `footer`가 `true`일 때만 푸터를 그리고 닫기 슬라이드(`footerOffsetY > 0`) 동안 `content.y + content.height` 아래로 클립하며, 오른쪽 미디어 패널은 `mediaPanelVisible && (mediaEnabled || !animateMedia || mediaProgress > 0)`일 때만 `(1 - mediaProgress) * (width - regions.media.x + 2)` 이동과 가로 클립·블러 원점(`dx`) 동기화로 그려 8px 우측 슬리버 및 본문 겹침을 방지한다. 독(`dock`) 테마의 `drawNavTransition`은 `2px` 인셋과 슬라이드 중 중복 정적 강조 생략을 적용한다. Studio 캡처 UI(`tools/DashboardPreviewUi.java`)는 `opaqueSnapshot`(`TYPE_INT_RGB`)과 macOS `osascript` JXA `NSPasteboardTypePNG` 쓰기를 사용해 클립보드 복사 시 RAW TIFF 대신 실제 PNG 데이터를 올린다.
