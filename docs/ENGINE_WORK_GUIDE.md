# 화면 작업 안내

JS 대시보드 화면을 고치거나 테마를 만들 때 먼저 읽는 문서입니다. 앱은 `engine/widget_canvas` 엔진 하나로 화면을 그립니다. 기존 엔진과 엔진 전환 버튼은 없습니다.

## 어디를 고치나

| 하려는 일 | 위치 |
| --- | --- |
| Glass Dock 화면의 부품과 페이지(차량, 마찰원, 온도 그래프, 카드, 홈, F1, 음악, 게이지, 그래프) | `app/src/main/java/com/veloster/dashboard/view/glass/GlassPages.java` |
| Glass Dock의 800×480과 와이드(1920×720) 배치 차이 | `view/glass/GlassFrame.java` |
| Glass Dock의 독, 페이지 전환, 터치 | `view/glass/GlassScreen.java` |
| Glass Dock 설정·진단 화면 | `view/glass/GlassSettings.java` |
| Glass Dock의 유리판, 글자, 색 | `view/glass/GlassInk.java` |
| Auto Rail 화면 | `view/JsPitRenderer.java`와 `view/overview`, `f1`, `gauge`, `graph`, `performance` |
| 테마 파일로 배치한 화면(Split Window와 Side View의 차량, 음악, 게이지, F1, 그래프) | 배치는 테마의 `layouts/overview.json`의 `screen`([형식](theme_engine_v3.md)), 부품은 `engine/widget_canvas`의 `screen/ScreenLayout.java`, 값 이름은 `view/screen/ThemeScreen.java` |
| 테마 값을 엔진 스타일로 바꾸는 곳 | `view/widget/WidgetThemeBridge.java` |
| 재질, 위젯 | `engine/widget_canvas/src` |
| 테마 색·배치·글꼴 | `themes/assets/themes/<테마>/` ([형식](theme_engine_v3.md)) |
| 화면 문구 | `translations/ko.json`, `en.json`을 고치고 `python3 scripts/generate_translations.py` |

Glass Dock은 화면 비율에 따라 두 배치 중 하나를 씁니다. 5:3이면 800×480, 8:3이면 1280×480 좌표로 그립니다(1920×720에서는 1.5배). 부품은 800×480 자리에서 한 번만 그리고, 와이드에서는 `GlassFrame`이 정한 거리만큼 옮깁니다. 그래서 카드 하나를 고치면 두 화면이 함께 바뀝니다. 음악 페이지만 배치가 달라 `wideMusic`에 따로 있습니다. 다른 비율이나 상단 메뉴에서는 공용 화면을 씁니다.

Glass Dock은 엔진의 위젯 트리를 쓰지 않고 `view/glass`에서 직접 그립니다. 그래서 Glass Dock의 카드나 게이지를 고쳐도 Auto Rail은 바뀌지 않습니다.

## 지킬 것

- Android 4.2.2(API 17), Java 7입니다. 람다와 API 18 이상 메서드를 쓰지 않습니다.
- 그리는 중에 객체를 만들지 않습니다. `Paint`, `Path`, 셰이더는 한 번 만들어 다시 씁니다.
- 새 코드에서는 `clipPath`를 쓰지 않습니다. 둥근 그림은 `BitmapShader`로 그립니다.
- 받지 못한 값은 `--`로 표시합니다. 추정한 값을 넣지 않습니다.
- 유온은 JS 화면에 넣지 않습니다.
- 새 디자인은 기준 화면을 재고, 시안을 승인받은 뒤 코드로 옮깁니다.
- 앱에 새 Java 파일을 추가하면 `studio/dashboard_runtime.py`의 파일 목록도 확인합니다. 빠지면 데스크톱 컴파일이 실패합니다.

## 화면을 그리지 못했을 때

`DashboardView.onDraw`가 오류를 잡아 `view/EmergencyScreen.java`를 보여 줍니다. 속도, RPM, 냉각수 온도와 오류 이름이 나오고, 화면을 누르면 전체 조망으로 돌아갑니다. 이 화면은 테마와 엔진을 쓰지 않으므로 의존하는 코드를 추가하지 않습니다. 데스크톱 시험에서는 그리기 오류가 나면 바로 실패합니다.

## 확인 순서

```sh
python3 tools/capture_screens.py /tmp/before      # 고치기 전
python3 tools/capture_screens.py /tmp/after       # 고친 뒤
python3 tools/capture_screens.py --compare /tmp/before /tmp/after
python3 scripts/test_ui.py                        # 화면 시험 전체
python3 scripts/test.py                           # Java 시험 전체
```

테마 파일로 배치한 화면은 `python3 tools/capture_trial_theme.py OUT`으로 상태별로 그려 봅니다. 앱에 넣기 전의 테마는 그 폴더를 뒤에 붙입니다.

Split Window와 Side View의 설정·성능 화면과 800×480이 아닌 화면은 공용 화면에 이 테마의 색과 평평한 재질을 입혀 씁니다.

구조만 바꿨다면 달라진 그림이 없어야 합니다. 모양을 바꿨다면 목록에 나온 그림을 직접 봅니다. 이 확인은 데스크톱 렌더러와 합성 데이터로 합니다. 차에서의 속도, 터치, 글꼴은 차에서 따로 확인합니다.

없앤 테마의 JSON은 엔진의 여러 스타일을 시험하려고 `tests/fixtures/theme_assets/`에 남겨 두었습니다. 앱에는 들어가지 않습니다.
