# 캔버스 테마 명세 (canvas_themes, schemaVersion 1)

> 이전 기록입니다. 기존 엔진, 엔진 전환 스위치(`WidgetEngineFlags`)와 `glass_dock`·`glass_dock_dark`·`auto_rail` 이외의 테마는 2026-12-25에 앱에서 제거했습니다. 지금 구조와 작업 방법은 [화면 작업 안내](ENGINE_WORK_GUIDE.md)를 따릅니다.

화면 배치(layout) · 위젯 시각값(widget) · 테마(colors/fonts)를 분리한 새 테마 규격이다.
구현은 `engine/canvas_theme/` (`com.veloster.dashboard.engine.canvastheme`)에 있고, 순수 Java 7 / API 17
코드라 `android.*`, `org.json`, 기존 `com.veloster.dashboard.theme|vehicle|view`에 의존하지 않는다.

## 1. 기존 테마와의 분리

- 기존 `themes/assets/themes/`와 `engine/theme/`(`ThemeSpec`, `ThemeJsonParser`)는 이 규격과 **무관**하다.
  서로의 파일을 읽거나 키를 섞지 않는다.
- 기존 키(`components`, `overview`, `f1`, `shell` 같은 `files` 항목, `schemaVersion: 3`)는 새 규격에서 **오류**다.
  자동 변환이나 무시는 하지 않는다.

## 2. 디렉터리 구조

```
canvas_themes/
  catalog.json
  <id>/
    manifest.json
    colors.json          (루트 테마 필수, 자식 테마 선택)
    fonts.json           (루트 테마 필수, 자식 테마 선택)
    widgets.json         (루트 테마 필수, 자식 테마 선택)
    layouts/<screenId>.json   (선택, manifest의 layouts에 적은 것만)
```

- `<id>`와 모든 테마 ID는 `^[a-z0-9][a-z0-9_-]*$`.
- manifest 안의 경로는 테마 디렉터리 기준 상대 경로다. 빈 경로, 앞의 `/`, `\`, 빈 구간(`a//b`), `..`, 제어 문자는 거부한다.
- JSON은 엄격하게 읽는다: 중복 키, 뒤에 남은 내용, 앞자리 0(`01`), 무한대 숫자, 깊이 64 초과를 거부한다.
- 모든 객체에서 **알 수 없는 키는 오류**다.

## 3. 스키마

### catalog.json

```json
{ "schemaVersion": 1, "themeIds": ["original", "child"] }
```

`schemaVersion`은 정확히 `1`. `themeIds`는 비어 있지 않고 중복이 없어야 한다.

### manifest.json

```json
{
  "schemaVersion": 1,
  "id": "child",
  "displayName": "Child",
  "extends": "original",
  "files": { "colors": "colors.json", "fonts": "fonts.json", "widgets": "widgets.json" },
  "layouts": { "f1": "layouts/f1.json" }
}
```

| 키 | 규칙 |
|---|---|
| `schemaVersion` | 정확히 `1` (`3` 등 다른 값은 거부) |
| `id` | 디렉터리 이름과 같아야 함 |
| `displayName` | 공백이 아닌 문자열 |
| `extends` | 선택. 카탈로그에 있는 테마 ID |
| `files` | 필수 객체. 키는 `colors`, `fonts`, `widgets`만. 적은 파일은 실제로 있어야 함 |
| `layouts` | 선택. `screenId → 상대 경로`. `screenId`는 `shell`, `overview`, `f1`, `graphs`, `gauges`, `performance`, `pit`, `media_bar`만. 파일이 실제로 있어야 함 |

`extends`가 없는 루트 테마는 `files.colors`, `files.fonts`, `files.widgets`를 모두 적어야 한다.

### colors.json

```json
{
  "schemaVersion": 1,
  "tokens": {
    "background": "#FF000000", "panel": "#FF101010", "panelRaised": "#FF202020",
    "stroke": "#FF303030", "textPrimary": "#FFFFFFFF", "textSecondary": "#FFAAAAAA",
    "accent": "#FF00AAFF", "warning": "#FFFFAA00", "critical": "#FFEE0000",
    "unavailable": "#FF555555", "brand": "#112233"
  },
  "backdrop": { "style": "gradient", "startColor": "background", "endColor": "#000000",
                "endXPercent": 60, "scanlineColor": "transparent" }
}
```

- 병합 후 의미 토큰 10개(`background`, `panel`, `panelRaised`, `stroke`, `textPrimary`, `textSecondary`,
  `accent`, `warning`, `critical`, `unavailable`)가 모두 있어야 한다.
- 사용자 토큰 이름은 `^[a-z][A-Za-z0-9]*$`(`transparent` 제외). 토큰 값은 `#RRGGBB`, `#AARRGGBB`, `transparent`만 쓴다(다른 토큰 참조 불가).
- `backdrop.style`: `none|solid|gradient`. `endXPercent`: 유한한 `0..100`. 기본값은 `none`, 시작·끝 색은 `background`, `endXPercent` 100, 스캔라인 `transparent`.
- **색 필드 값**(위젯, backdrop): 병합된 토큰 이름, `transparent`(`0x00000000`), `#RRGGBB`, `#AARRGGBB`. 없는 토큰이나 잘못된 형식은 거부한다.
  토큰은 병합이 끝난 뒤 해석하므로 부모 위젯이 `accent`를 쓰고 자식이 `accent`를 바꾸면 자식 값이 적용된다.

### fonts.json

```json
{
  "schemaVersion": 1,
  "fontCatalog": {
    "sans": { "name": "Sans", "weights": { "400": "", "700": "fonts/sans-bold.ttf" } }
  },
  "textStyles": {
    "common":   { "fontId": "sans", "weight": 400, "sizeScale": 100 },
    "scopes":   { "f1": { "weight": 700 } },
    "elements": { "speed": { "fontId": "sans", "sizeScale": 150 } }
  }
}
```

- `weights` 키는 `"100"`..`"900"`(100 단위). 값 `""`은 플랫폼 기본 글꼴, 그 외는 테마 디렉터리 기준 상대 경로.
- 각 굵기 항목은 그것을 정의한 테마 ID(`ownerThemeId`)를 보존한다. 글꼴 파일은 그 테마 디렉터리에서 찾는다.
- 병합 후 모든 글꼴 가족은 `name`과 굵기 하나 이상이 있어야 한다.
- `common`은 병합 후 `fontId`, `weight`, `sizeScale`이 모두 있어야 한다. `scopes`/`elements` 항목은 일부만 적어도 된다.
- `weight`는 `100..900`(100 단위), `sizeScale`은 정수 `50..200`(%).
- `textStyles`와 `widgets`에서 쓰는 모든 `fontId`는 병합된 `fontCatalog`에 있어야 한다.

### widgets.json

```json
{
  "schemaVersion": 1,
  "box": { "fillColor": "panel", "cornerRadius": 8, "material": "liquid_glass" },
  "gauge": { "trackColor": "stroke", "strokeWidth": 6 },
  "elements": {
    "f1.speedGauge": { "widgetType": "gauge", "valueColor": "warning", "showNeedle": true }
  }
}
```

최상위 키는 `schemaVersion`, 위젯 블록 8개, `elements`만 허용한다. 블록 안에는 아래 시각 필드만 쓸 수 있다.

| 블록 | 허용 필드 |
|---|---|
| `box` | `fillColor`, `strokeColor`, `textColor`, `cornerRadius`(≥0), `cornerShape`(`round\|squircle\|chamfer_4\|chamfer_diag`), `cornerMask`(`-1` 또는 `0..15`), `strokeWidth`(≥0), `material`, `blurRadius`(`0..36`), `topAlpha`(`0..255`), `bottomAlpha`(`0..255`), `highlightColor`, `shadowColor` |
| `text` | `textColor`, `mutedColor`, `fontId`, `weight`, `sizeScale`(`50..200`) |
| `control` | `fillColor`, `pressedColor`, `focusedColor`, `textColor`, `disabledFillColor`, `disabledTextColor`, `cornerRadius`(≥0), `material` |
| `media` | `backgroundColor`, `textColor`, `mutedColor`, `staleOverlayColor`, `cornerRadius`(≥0), `material` |
| `gauge` | `trackColor`, `valueColor`, `textColor`, `mutedColor`, `strokeWidth`(>0), `variant`(`arc\|linear`), `showTicks`, `showNeedle`, `showText`(bool) |
| `graph` | `backgroundColor`, `lineColor`, `gridColor`, `zeroLineColor`, `strokeWidth`(>0) |
| `image` | `placeholderColor`, `staleOverlayColor`, `cornerRadius`(≥0), `fit`(`stretch\|contain\|cover`) |
| `shiftIndicator` | `lowColor`, `midColor`, `highColor`, `inactiveColor`, `shiftColor`, `textColor`, `mutedColor` |

`material`은 `flat|material_auto|liquid_glass`.

`elements`는 `요소 ID → { "widgetType": <블록 이름>, ...그 블록의 필드 }`. 요소 ID는 `^[A-Za-z0-9][A-Za-z0-9_.:-]*$`.
자식 테마가 같은 요소 ID의 `widgetType`을 바꾸면 거부한다.

**배치·크기 키 금지**: `widgets.json` 안 어디서든(최상위, 블록, 요소, 중첩 값) 다음 키가 나오면 거부한다.
`x`, `y`, `width`, `height`, `left`, `top`, `right`, `bottom`, `padding`, `paddingLeft`, `paddingTop`,
`paddingRight`, `paddingBottom`, `margin`, `gap`, `horizontalGap`, `verticalGap`, `columns`, `rows`,
`grid`, `span`, `bounds`, `position`, `layout`. 배치는 `layouts/<screenId>.json`에서만 다룬다.

## 4. `extends` 상속

- 부모가 카탈로그에 없으면 거부, 순환(`A→A`, `A→B→A` …)도 거부한다.
- 병합 순서는 루트 조상 → … → 자기 자신이며, 뒤에 오는 값이 이긴다.

| 대상 | 병합 단위 |
|---|---|
| `colors.tokens` | 토큰 이름별 |
| `colors.backdrop` | 필드별 |
| `fonts.fontCatalog` | 가족별 `name`, 굵기별 경로(정의한 `ownerThemeId` 유지) |
| `fonts.textStyles.common` | 필드별 |
| `fonts.textStyles.scopes` / `elements` | ID별, 그 안에서 필드별 |
| `widgets.<블록>` | 필드별 |
| `widgets.elements` | 요소 ID별, 그 안에서 필드별 |
| `layouts.<screenId>` | 대체하지 않고 **목록으로 누적**: 루트 조상 → 자기 순서의 `LayoutOverrideRef(themeId, relativeAssetPath)` |

`relativeAssetPath`는 에셋 루트 기준 경로(예: `canvas_themes/original/layouts/f1.json`)다.
배치 파일 내용의 해석과 적용은 이 단계 범위 밖이다.

## 5. 위젯 스타일 3단 해석

`CanvasThemeSpec.resolveBox|Text|Control|Media|Gauge|Graph|Image|ShiftIndicator(elementId)`는
항상 다음 순서로 덮어쓴다.

1. **엔진 대체값** — `CanvasThemeDefaults` (테마와 무관, Stage 1 `WidgetThemeBridge`의 테마 없음 값,
   `GaugeStyle.dashboard()`, `ShiftIndicatorStyle.dashboard()`와 같음)
2. **테마 widgets** — 병합된 `widgets.<블록>`
3. **요소 ID 수정** — 병합된 `widgets.elements.<elementId>`

- `elementId`가 `null`이거나 `elements`에 없으면 2단까지만 적용한다.
- 요소의 `widgetType`이 요청한 종류와 다르면 `IllegalArgumentException`.
- 결과는 불변 값 객체(`ResolvedBoxStyle` 등)이며 색은 ARGB `int`로 해석돼 있다.
- 카탈로그를 읽을 때 모든 블록과 요소를 한 번씩 해석해 보므로 잘못된 토큰·글꼴 참조는 로딩 단계에서 실패한다.

## 6. 테마가 없을 때

`CanvasThemeCatalog.resolveOrFallback(id[, logger])`:

- `id`가 카탈로그에 있으면 그 테마를 돌려주고 로그를 남기지 않는다.
- `id`가 `null`이거나 없으면 `FallbackLogger.onFallback(요청 ID, "original", 이유)`를 호출하고
  `original` 테마를 돌려준다. 기본 로거는 `System.err`에 쓴다.
- `original`도 없으면 `IllegalStateException`.

카탈로그·매니페스트·파일 중 하나라도 규칙을 어기면 `load(...)` 전체가 `IllegalArgumentException`으로 실패한다
(일부 테마만 건너뛰지 않는다).
