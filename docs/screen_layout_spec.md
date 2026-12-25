# 화면 레이아웃 규격

> 이전 기록입니다. 기존 엔진, 엔진 전환 스위치(`WidgetEngineFlags`)와 `glass_dock`·`glass_dock_dark`·`auto_rail` 이외의 테마는 2026-12-25에 앱에서 제거했습니다. 지금 구조와 작업 방법은 [화면 작업 안내](ENGINE_WORK_GUIDE.md)를 따릅니다.

`screens/catalog.json`은 `schemaVersion: 1`과 화면 ID에서 상대 JSON 파일명으로의 `screens` 매핑을 가진다. 허용되는 `screenId`는 `shell`, `overview`, `f1`, `graphs`, `gauges`, `performance`, `pit`, `media_bar` 8종뿐이다. 각 `screens/<screenId>.json`은 `schemaVersion`, 파일명과 일치하는 `screenId`, `rootId` (`root`), ID별 노드 사전 `nodes`만 가진다. 노드는 루트에서 모두 도달할 수 있는 순환 없는 트리를 이룬다.

노드의 `widgetType`은 `box`, `text`, `control`, `media`, `gauge`, `graph`, `image`, `shiftIndicator` 중 하나다. `layoutMode`는 `none`(기본값), `box`, `row`, `column`, `grid`, `absolute` 중 하나다. 허용 필드는 `widgetType`, `layoutMode`, `rect`, `padding`, `gap`, `grid`, `signal`, `action`, `elementId`, `children`이다. `rect`는 x, y, width, height를 가지며 너비와 높이는 음수가 아니다. `padding`은 left, top, right, bottom, `gap`은 horizontal, vertical을 가지며 값은 음수가 아니다. `padding`과 중복 없는 자식 ID 배열 `children`은 box에만 허용한다.

`grid`는 `columns`, `rows`, `rowWeights`, `columnWeights`, `column`, `row`, `columnSpan`, `rowSpan`을 허용한다. 행과 열 수 및 span은 양의 정수, 인덱스는 0 이상의 정수, 가중치는 양수다. `signal`과 `action`은 빈 문자열이 아니며 `elementId`는 영숫자로 시작하고 영숫자, `_`, `.`, `:`, `-`만 쓴다.

색상, 글꼴, 크기 배율, 재질, 흐림, 모서리, 그림자, 배경 효과, 토큰, 팔레트, 테마 및 스타일 등 시각 속성은 화면 JSON에 넣지 않는다. 화면 구조는 기본 `screens/`를 기준으로 부모 테마, 현재 테마 순서로 키 단위 병합한다. 같은 키는 후자가 대체하고 지정되지 않은 키는 상속한다.

`computeBounds`는 병합된 트리와 사용 가능한 영역을 받아 padding, gap, 배치 방식 및 grid 위치와 가중치를 적용해 각 노드의 경계를 계산한다. 렌더링 계약의 `ScreenRenderPipeline`(`Step` 열거형) 순서는 1. `INIT_ENGINE`(렌더 엔진 초기화), 2. `READ_SETTINGS`(설정 읽기), 3. `RESOLVE_THEME_MANIFEST`(새 규격 테마 manifest 해석), 4. `RESOLVE_LAYOUT`(레이아웃 해석·병합), 5. `COMPUTE_BOUNDS`(`computeBounds` 배치 계산), 6. `BIND_WIDGETS`(위젯 연결), 7. `APPLY_THEME_STYLES`(테마 스타일 적용), 8. `DRAW`(그리기)다. 추가 허용 전이는 `DRAW`에서 다음 프레임 데이터 갱신을 위해 `BIND_WIDGETS`로 이동하는 경로(`8 → 6 → 7 → 8`)와, `INIT_ENGINE` 이후 어느 단계에서든 테마·화면·크기 변경 시 `READ_SETTINGS`로 돌아가는 경로뿐이며, 그 외 순서 위반은 `IllegalStateException`을 던진다. 이 문서는 계약이며 런타임 구현 완료를 뜻하지 않는다.

`scripts/build.py`는 Dashboard 빌드에서 `screens/`를 임시 `screen-assets/screens/`로 복사하고 에셋 루트에 추가한다. APK에는 `assets/screens/` 아래에 패키징된다.
