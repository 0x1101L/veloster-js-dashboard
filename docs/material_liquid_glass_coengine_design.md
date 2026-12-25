# Material 3 · Liquid Glass Co-Engine 디자인 시스템 규격

> 이전 기록입니다. 기존 엔진, 엔진 전환 스위치(`WidgetEngineFlags`)와 `glass_dock`·`glass_dock_dark`·`auto_rail` 이외의 테마는 2026-12-25에 앱에서 제거했습니다. 지금 구조와 작업 방법은 [화면 작업 안내](ENGINE_WORK_GUIDE.md)를 따릅니다.

- 작성일: 2026-12-05 (KST)
- 대상 저장소: `dashboard/js` (`engine/widget_canvas/`, `app/`)
- 목적: `widget_canvas` 공용 엔진이 Material 3(`MaterialAutoMaterial`)와 Apple WWDC25 Liquid Glass(`LiquidGlassMaterial`)를 하나의 semantic widget tree 위에서 일관되게 렌더링하기 위한 설계·토큰·광학 매핑 기준을 정의한다.

---

## A. Material Design 3 & Android Auto 다크 테마 원칙 → `MaterialSurfaceTokens` / `MaterialAutoMaterial` 매핑

### 1. 핵심 디자인 원칙
- **빠른 판독성(Glanceability)**: Android Auto 가이드라인의 4.5:1 이상 전경/배경 대비 목표와 흐림(blur) 없는 명확한 카드 분리를 준수한다.
- **표면 계층(Tonal Elevation)**: 그림자 남발 대신, 어두운 표면 위에 키 컬러(accent/primary)를 단계별 비율로 혼합해 깊이감을 표현한다.
- **절제된 외곽선과 형태(Shape Scale)**: 유리질 반사 효과를 배제하고 `outline` / `outlineVariant`와 역할별 곡률(XS ~ Full/capsule)로 구조를 구분한다.

### 2. `MaterialSurfaceTokens` / `MaterialAutoMaterial` 매핑

| 디자인 요소 | Material 3 / Android Auto 원칙 | Co-Engine 구현 매핑 |
|---|---|---|
| **Tonal Elevation (Level 0..5)** | Elevation 단계에 따라 surface 위에 primary/key tint를 가산 혼합해 계층 형성 | `MaterialSurfaceTokens.tonalSurfaceColor`가 sRGB 공간에서 `key tint`를 **0% / 5% / 8% / 11% / 12% / 14%** 비율로 혼합(`Level 0` → `Level 5`). `WidgetThemeBridge`가 역할별 계층 부여 (`DATA_CARD` = 1, `PANEL`/`SETTINGS_GROUP` = 2, `MEDIA_CONTAINER`/`GEAR_CARD` = 3, `NAVIGATION_DOCK`/버튼 = 4) |
| **경계선 (`outline` vs `outlineVariant`)** | 강조/선택 상태는 `outline`, 일반 카드 구분은 저대비 `outlineVariant` 사용 | `MaterialAutoMaterial`이 기본(`outlineEmphasized=false`)에서 `MaterialSurfaceTokens.outlineVariantColor`로 외곽선을 tonal surface 쪽 45% 완화(또는 미지정 시 neutral 혼합)하고, 선택 탭·활성 미디어 바(`strokeOverride == theme.accent`)에만 선명한 `outline` 적용 |
| **내부 유리질 반사선 제거** | Material 3 표면은 불투명/반불투명 단색 tonal surface이며 상단 유리 광택이 없음 | 기존 `MaterialAutoMaterial`에 남아 있던 고정 비-Material 흰색 내부 반사선(`0x55ffffff`, 1px inner stroke) 제거 |
| **M3 Shape Scale** | Small/Medium/Large/ExtraLarge 및 Full(capsule) 반경을 컴포넌트 크기에 맞게 적용 | 기존 `Math.min(18, style.cornerRadius)` 인위적 18px 상한 제거. `Math.min(style.cornerRadius, min(width, height) / 2f)`로 XS~Full/capsule 반경이 정확히 표현되도록 정규화 |
| **대비 및 상태 색 보존** | 텍스트/아이콘 대비 **4.5:1** 목표; 색상만으로 상태를 전달하지 않음 | 정상/경고/위험/미수신(`normal`/`warning`/`critical`/`missing`/`stale`) 시맨틱 기호와 텍스트 계층을 유지한 채 배경 명도 대비 확보 |

---

## B. Apple WWDC25 Liquid Glass HIG 원칙 → `LiquidGlassOptics` / `LiquidGlassMaterial` 매핑

### 1. 핵심 디자인 원칙
- **탐색/제어 레이어와 콘텐츠 레이어의 분리**: Liquid Glass는 dock·상단 제어·플로팅 카드 등 탐색/제어 레이어에 사용하고, 콘텐츠 영역(배경 아트워크 등)과 분리한다. 비선택 dock 아이콘에 거친 불투명 pill 박스를 씌우지 않는다.
- **연속 곡률(Squircle)과 동심원(Concentricity)**: 카드와 내부 하이라이트 림은 직선-원호 접합이 아닌 연속 곡률과 동심원 오프셋을 유지한다.
- **환경 반응형 투명도 및 가독성 보호**: 배경 밝기와 접근성(`Reduce Transparency`) 설정에 따라 불투명도와 대비를 안전하게 조절한다.

### 2. `LiquidGlassOptics` / `LiquidGlassMaterial` 매핑

| 디자인 요소 | Apple WWDC25 Liquid Glass HIG 원칙 | Co-Engine 구현 매핑 |
|---|---|---|
| **다중 패스 블러 & 광학 생동감** | 뒤 콘텐츠의 색과 형태를 부드럽게 투과시키며 채도를 살짝 살려 유리 질감 부여 | 다운스케일된 4-entry LRU 캐시에서 H→V→H→V **2-pass separable box blur**로 가우시안 유사 부드러움을 근사하고, 캐시 생성 시 채도 **`1.12f`** 광학 생동감(vibrancy) 보정을 1회 적용. 번들 `f1_2`처럼 `surfaceBlur` 키가 생략된 `glass` 역할은 기본 블러 반경(`NAVIGATION_DOCK`/`MEDIA_CONTAINER`/`PANEL`/`SETTINGS_GROUP` = 14, 카드·버튼 = 10)으로 자동 동작하며, 명시적 `surfaceBlur: 0`, `blurLevel=3`(끄기), `Reduce Transparency`에서는 0(끄기)을 유지 |
| **연속 Squircle 모서리** | 표준 원호(`roundRect`)보다 매끄러운 곡률 전이(continuous corners) | 각 모서리를 2개 cubic Bézier 세그먼트로 연결하는 4차 초타원(quartic superellipse) 근사 squircle `Path` (`LiquidGlassOptics.buildSquirclePath`) 생성으로 접선 불연속 꺾임 완화 |
| **동심원 내부 림(Concentric Inner Rim)** | 외부 패딩/인셋에 비례해 내부 곡률이 줄어드는 동심원 구조 | `innerRadius = Math.max(0, outerRadius - inset)` 공식으로 외부 곡률과 동심원을 이루는 내부 `Path` / `RectF` 산출 |
| **대각선-수직 Frost 반투명 그라데이션** | 상단 입사광과 하단 깊이감을 표현하는 반투명 표면 레이어 | 단일 단색 fill 대신 `(x, y)` → `(x + 0.65w, y + h)` 대각선-수직 혼합 `LinearGradient`(`topAlpha` → `bottomAlpha`)로 layered frost 반투명 표면 렌더링 |
| **방향성 스페큘러 하이라이트** | 광원 방향에 따른 가장자리 유리 반사광 | 균일 `0x66ffffff` 테두리 대신 대각선 `(x, y)` → `(x + w, y + h)` `LinearGradient` 스페큘러 림 하이라이트(`specularColor` → `0.3×`) 적용 |
| **2단 부유 그림자(Ambient Shadow)** | 탐색/제어 레이어가 콘텐츠 위에 떠 있음을 나타내는 부드러운 그림자 | `clipPath` 없이 2단 soft ambient drop shadow(`y + 2px` α 0.55 + `y + 4px` α 0.45 `shadowColor`)로 부유감 표현 |
| **접근성 및 배경 휘도 대응** | `Reduce Transparency` 및 밝은 배경 위의 가독성 확보 | `Reduce Transparency` 활성화 시 블러/투명도를 낮춘 고불투명 fallback 표면으로 전환하며, 배경 평균 휘도(backdrop luminance)를 인식해 틴트/딤(dimming) 알파를 보정 |
| **좌측 Dock 정합성** | 비선택 탐색 아이콘에 과도한 불투명 pill 박스 지양 | 좌측 dock의 비선택 아이콘은 배경 박스를 생략하거나 최소 투명 림만 유지하고, 활성/선택 항목에만 Glass pill 강조 적용 |

---

## C. Android API 17 / Java2D 호스트 한계 정직 명기

본 Co-Engine 설계와 구현은 **Android API 17(Jelly Bean 4.2.2) 대상 2D Canvas** 및 **호스트 Java2D(`android.graphics` 대역)** 환경에 맞춘 근사치이며, 다음 한계를 명확히 구분한다.

1. **실시간 GLSL 광학 굴절·렌징 미지원**: `LiquidGlassMaterial`은 `Canvas` + `BitmapShader` + `LinearGradient` + `Path` 기반의 2D 소프트웨어/HWUI 근사 렌더링이다. Apple 플랫폼의 실시간 Metal/GLSL optical lensing, 색수차(chromatic aberration), 물리적 굴절(refraction)을 수행하지 않는다.
2. **iOS UIKit Dynamic Color / SwiftUI API 미사용**: Liquid Glass 팔레트와 Material 3 토큰은 정적/반정적 sRGB 계산값이며, iOS `UIColor` dynamic color provider나 Android 12+ `DynamicColors` / Compose Material 3 런타임 API를 사용하지 않는다.
3. **호스트 Java2D와 실기기 성능·발색 차이**: 호스트에서 측정한 블러 캐시·프레임 시간과 PNG 스크린샷은 Java2D 대역 기반 합성 결과이며, 실제 Android API 17 기기의 Skia/Dalvik 성능, 메모리 대역폭, 차량 디스플레이 감마·주변광 반사를 대체하지 않는다.

---

## D. 유저 검증 게이트 (구/신 엔진 6장 비교 스크린샷)

- **실행 명령**: `python3 studio/layout_editor.py --export-comparison <dir>` (`legacy` vs `widget_canvas` × `original`, `material_auto_cowork`, `f1_2`, 시계 `12:00` 고정)
- **검증 기준 및 판정 기록**: [verification_template.md](file:///Users/horyeong/projects/car/dashboard/js/@memory/20_documents/verification_template.md#L57-L100) §4 (Paca 정본 `Templates/검증 템플릿`) 참조.

## 현재 형태·배경·입력 계약

`CornerShape`의 `ROUND`, `SQUIRCLE`, `CHAMFER_4`, `CHAMFER_DIAG`와 4-모서리 비트마스크(`chamferCorners`)는 `WidgetStyle.cornerMask` 및 `ShapePathBuilder`를 통해 세 Material이 공통으로 처리한다. 테마 JSON의 `cornerShape`·`chamferCorners`와 명시적 0 블러 우선순위는 [테마 규격](theme_engine_v3.md#widget-canvas-모서리와-블러-명시값)을 따른다. 사진 배경은 원본 비트맵을 cover-fit으로 사용하고, 사진이 없고 유효 블러 반경이 양수일 때만 합성 gradient/scanline 배경을 만든다. 입력 시 Material은 tonal state layer와 ripple, Glass는 press tint와 specular 강화, Flat은 highlight를 사용한다. 전환·접근성 및 푸터·설정 버튼 동작은 [구조 문서](widget_canvas_architecture.md#모서리입력전환-계약-현재-소스)에 정리한다.

2026-12-05 15:27 KST 비교 manifest(`docs/evidence/widget_canvas/render_comparison/comparison_manifest.json`)의 384,000픽셀 대비 차이는 Original `2,294` (`0.60%`), Material Auto `301,487` (`78.51%`), F1 `316,705` (`82.48%`)이다. 이는 호스트 Java2D 합성 화면 비교이며 Android API 17 기기나 실차 UI 검증이 아니다.
