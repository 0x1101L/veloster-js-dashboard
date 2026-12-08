# 레이아웃 스튜디오 글꼴 설정 규격

이 문서는 Dashboard 글꼴 설정의 목표와 구현 계약을 정의한다. 구현 현황과 남은 검증은 아래 `현재 상태`와 `확인된 미해결 충돌`을 기준으로 판단한다. 항목 조사와 변경 전 글꼴 역할 현황은 [글꼴 적용 대상 조사](TYPOGRAPHY_ROLE_INVENTORY_20261123.md)를 참고한다.

## 목표와 금지 규칙

대시보드에서 실제 그리는 모든 텍스트의 글꼴, 굵기, 크기를 독립적으로 지정한다. `body`, `numeric`, `display` 같은 텍스트 역할을 저장 스키마, 렌더러 결정, 에디터의 선택 항목에서 제거한다. 문자열 내용, 숫자 포함 여부, 언어, 유효 상태를 보고 글꼴·굵기·크기를 선택하는 규칙을 두지 않는다.

공통값을 먼저 적용하고, 화면·그룹·카드 종류·카드 인스턴스·텍스트 항목에서 명시한 속성만 차례로 덮어쓴다. 어느 위치에서도 사용자가 지정하지 않은 속성은 바로 상위 경로의 값을 쓴다. 명시값이 없다는 것은 상속을 뜻한다. `null`, `auto`, 글꼴 역할 값은 상속 표식으로 저장하지 않는다.

전체 조망의 개별 카드에서는 화면 공통, 카드 종류 공통, 현재 신호 또는 카드 종류의 같은 텍스트 항목, 개별 카드 공통, 개별 텍스트 항목 순서로 적용한다. 따라서 같은 신호를 쓰는 두 카드에 공통 항목 설정이 적용되면서도 각 카드는 속성별로 따로 덮어쓸 수 있다. 기기에서 신호를 바꾸면 그 신호에 명시된 항목 설정을 적용한다.

## 설정 모델과 우선순위

글꼴 파일 목록과 텍스트 스타일 선택을 분리한다.

- `fontCatalog`는 안정적인 글꼴 ID, 사용자에게 보일 이름, 제공하는 굵기별 파일을 등록한다. 예: `pretendard`, `inter_mono`. 각 굵기는 400, 500, 600, 700 등 실제 파일이 있는 값으로 등록한다. API 17에서 사용할 정적 글꼴 파일도 굵기별로 등록하며 파일별 출처 테마를 보존한다.
- `textStyles.common`은 공통 기본값인 `fontId`, `weight`, `sizeScale`을 가진다. `sizeScale`의 기준은 렌더러가 전달하는 해당 항목의 기본 논리 크기 100%다. 값이 100이면 기존 레이아웃 크기, 그보다 작거나 크면 해당 기본 크기에 비례한다.
- 화면·그룹·카드 종류·카드 인스턴스·텍스트 항목은 `fontId`, `weight`, `sizeScale` 가운데 원하는 속성만 지정한다. 저장하지 않은 나머지 속성은 상위 단계에서 각각 상속한다.
- 각 렌더러는 문자열을 검사하지 않고 텍스트 ID와 명시적인 상속 경로를 스타일 조회기에 전달한다. 조회 우선순위는 `테마 공통 → 페이지 → 페이지 내 그룹/카드 종류 → 특정 카드 인스턴스 → 텍스트 항목`이다. 실제 해당 항목에 존재하는 경로만 적용한다.
- 화면에 맞게 글자를 축소해야 할 때는 상속으로 정해진 크기를 상한으로 삼고 최종 측정값을 렌더링에 사용한다. 설정된 크기와 공간 맞춤 후의 최종 크기는 구분해 보여준다. 측정·자르기·정렬·그리기에 같은 글꼴과 크기를 사용한다.

개념적인 저장 예시는 다음과 같다. 최종 JSON의 파일 경로와 키는 구현 설계에서 이 구조를 유지하면서 확정한다.

```json
{
  "fontCatalog": {
    "pretendard": {
      "name": "Pretendard",
      "weights": {"400": "fonts/Pretendard-Regular.otf", "700": "fonts/Pretendard-Bold.otf"}
    },
    "inter_mono": {
      "name": "Inter Mono",
      "weights": {"500": "fonts/InterMono-Medium.ttf", "700": "fonts/InterMono-Bold.ttf"}
    }
  },
  "textStyles": {
    "common": {"fontId": "pretendard", "weight": 400, "sizeScale": 100},
    "scopes": {"overview": {"fontId": "pretendard"}},
    "elements": {
      "overview.card.engine_speed.value": {"fontId": "inter_mono"}
    }
  }
}
```

여기서 속도 값은 글꼴만 바꾸므로 굵기와 크기는 가장 가까운 상위 설정에서 각각 상속한다. 예시에서는 Inter Mono에 400 파일이 없으므로 사용된 대체 파일과 그 사실을 표시해야 한다. `Track 1`, `12:34`, `P`, `—`도 내용과 관계없이 해당 텍스트 ID의 설정을 그대로 쓴다.

부모 테마와 자식 테마의 설정은 같은 경로의 속성별로 먼저 합친다. 그 결과에 대해 공통에서 항목까지의 우선순위를 적용한다. 따라서 부모 테마가 항목의 굵기를 지정했다면 자식 테마의 공통 굵기보다 그 항목 값이 우선한다. 자식에서 공통과 같은 굵기를 적용하려면 항목의 굵기를 원하는 값으로 명시한다. 현재 단계의 값을 제거하면 부모 테마의 같은 경로에 지정된 값이 다시 나타날 수 있다.

크기는 해당 텍스트의 레이아웃 기본 크기에 최종 `sizeScale` 하나만 적용한다. 상위와 하위 배율을 곱하거나 기존 역할별 배율을 추가로 적용하지 않는다. 상위 단계의 배율은 하위 단계에 직접 지정된 배율로 대체된다.

## 식별자와 반복 요소

모든 그리기 호출에는 문서화된 안정 ID를 부여한다. 반복 항목은 배열 인덱스나 화면 위치를 ID로 삼지 않는다. 카드 인스턴스 ID는 카드가 이동하거나 재배치돼도 유지한다. 텍스트 하위 ID는 카드 ID 아래의 `title`, `value`, `unit`, 보조 라벨처럼 의미 단위로 식별한다.

카드 종류별 공통값을 제공하더라도 카드 인스턴스와 각 하위 텍스트의 독립 지정을 막지 않는다. 같은 신호가 두 카드에 나타나면 각 카드 인스턴스 ID를 통해 따로 설정할 수 있다. DCT 좌·우 온도처럼 현재 한 문자열로 합쳐진 표시도 항목별로 따로 선택할 수 있게 각각 측정하고 그린다. 그래프 등 고정 슬롯도 위치 번호 대신 설정이 따라갈 대상의 안정 ID를 사용한다.

에디터는 렌더러에 연결된 ID만 보여준다. ID 레지스트리와 렌더러 연결 검사는 단일 정본에서 관리하거나 자동 검증하여 목록과 실제 적용이 어긋나지 않게 한다. 문자열에서 ID를 자동 추측하거나 아직 연결되지 않은 항목을 선택 가능하다고 표시하지 않는다.

## 에디터 동작

테마 설정 → 글꼴에서 글꼴 파일 등록과 `테마 공통` 글꼴·굵기·크기를 설정한다. 각 페이지의 글꼴 편집 메뉴에서는 그 화면에 실제 존재하는 텍스트 항목을 각각 편집한다. 해당 화면에 적용되는 페이지·그룹·카드 종류·인스턴스 공통값도 그 화면의 계층에서 관리한다.

각 속성은 별도로 `상속`하거나 직접 지정한다. 화면에는 속성별 최종 적용값, 값의 출처 경로, 현재 단계의 직접 지정 여부를 함께 보여준다. 부모 테마 상속과 해당 테마의 공통 설정은 구분한다. 개별 글꼴을 변경해도 굵기와 크기를 복사하거나 바꾸지 않는다. `상속` 동작은 현재 단계의 해당 속성만 제거하며 가까운 상위 명시값을 다시 적용한다.

미리보기는 실제 테마 렌더러와 같은 조회 결과를 사용한다. 사용자가 선택한 글꼴을 불러오지 못하거나 해당 굵기 파일이 없으면 실제 사용된 대체 글꼴과 파일 경로를 표시하고 저장·미리보기에서 숨기지 않는다.

## 기존 설정 이전

새 구조가 기준이며 `body`, `numeric`, `display`, `fontRole`, 역할별 배율 및 역할별 굵기 설정은 최종 저장 모델에 남기지 않는다. 코드에서 옛 키를 계속 읽어 런타임 fallback으로 쓰지 않는다.

이전은 명시적인 일회성 변환으로 수행한다. 기존 테마에서 글꼴 파일과 정적 굵기 파일을 글꼴 ID 카탈로그 항목으로 옮긴다. 기존 항목별 명시 설정은 식별자가 가리키는 같은 항목의 새 속성으로 바꾼다. 기존 역할을 문자열이나 화면 의미로 재판정하지 않는다. 역할 기반 크기·굵기 사용으로 변경 전후가 달라지는 항목은 전체 텍스트 ID 대조표와 프리뷰로 검토하고, 숫자 여부 기반 과거 동작은 유지하지 않는다.

사용자 초안과 소스 테마는 변환 전에 백업 또는 별도 검토 가능한 초안으로 보존한다. 부모·자식 테마를 합칠 때 글꼴 정의와 각 굵기 파일의 실제 소유 테마를 항목별로 유지한다. 부모 파일을 자식 폴더에서 찾지 않도록 한다. 변환은 원본 테마를 직접 덮기 전에 결과 검증과 diff 검토가 가능해야 한다.

Liquid Glass F1 numeric values normally inherit the theme-wide Pretendard, but `f1.speed.value` is an explicit Inter Mono 700 exception. Keep per-element weight overrides and verify the speed face resolves through the parent's bundled static Inter Mono bold file. Display-width fitting remains separate from font selection.

## 최소 검증 기준

- 스키마와 런타임에서 역할 기반 키·조회 경로가 사라졌는지 확인한다. `fontRole`, `body`, `numeric`, `display` 기반 코드가 사용자 설정을 결정하지 않아야 한다.
- 글꼴·굵기·크기 각각에 대해 공통 상속, 중간 단계 덮어쓰기, 개별 덮어쓰기, 한 속성만 상속 해제, 저장 후 다시 열기, 부모 테마 상속을 검사한다.
- 같은 ID의 문자열을 `Track 1`, `Track`, `12:34`, `P`, `—`로 바꿔도 설정이 유지되는지 검사한다.
- 같은 신호의 중복 카드, 카드 이동·재배치, DCT 좌우 값의 독립 설정을 검사한다.
- API 17 정적 파일, 각 굵기의 파일 출처, 상속 테마의 부분 덮어쓰기, 파일 누락 시 실제 대체 경로를 검사한다.
- 전체 화면의 ID 정본과 실제 Canvas 그리기 호출이 일치하는지 검사하고, 측정 글꼴과 그리기 글꼴이 일치하는지 미리보기에서 확인한다.
- 코드 검사, 데스크톱 미리보기, 실제 기기 및 차량 검증을 서로 구분해 기록한다. 앱을 재시작할 때는 기존 초안을 확인하고 보존한다.

## 2026-12 host completion follow-up

Layout Studio host/editor behavior was re-exercised on 2026-12-02: `python3 tests/test_layout_editor.py` (38 tests), `python3 tests/test_layout_editor_ui.py` (2 tests), `python3 tools/test_theme_v3_editor_e2e.py` (production command protocol, isolated font/role edits and save), `python3 tools/layout_editor.py --check` (1,740 preview/editor renders, live edit, invalid-value rejection, source isolation), `python3 tests/test_theme_v3_shell.py` (real DashboardView shell and theme assets), `python3 tests/test_js_diagnostics_renderer.py` (1 test), and `python3 scripts/test.py` (28 synthetic Java host programs) passed. The focused shell runner records element identity per draw, and the negative test observes `f1.speed.value` on the actual F1 page, verifies Inter Mono, and proves that injected Pretendard is rejected for the speed assertion and injected Inter Mono is rejected for a general-text assertion. It also directly probes the draw recorder: one `record("f1.speed.value", ...)` is consumed by the next draw, while the immediately following draw without a new record has a null ID. The regular shell checks require the speed draw on the active F1 page and ensure non-speed draws have a fresh non-null ID, do not use the speed face, and match bundled Pretendard. The speed exception is an explicit `f1.speed.value` `fontId: inter_mono`, `weight: 700` entry in `f1_2/fonts.json`; `ThemeManifestTest.java` confirms it resolves to the inherited bundled `InterMono-Bold.ttf` without fallback. Typography assertions map effective font ID, weight, source path and fallback to isolated edits, runtime resolution, and the command protocol's preview document. `git diff --check` passed; the pre-existing 84 modified tracked paths and 17 untracked paths remain present, including the fonts backup and two performance preview PNGs. The UI test covers Swing navigation, panel persistence and observed-size labeling, not browser UI. Browser interaction, Java 7 target, Android/APK, device, and vehicle verification are not claimed. Focused migration CLI regression coverage includes read-only check, ambiguity/conflict rejection, validation of every input before writing, backup preservation, idempotent re-run and alias-path rejection. See [Theme text-ID migration safety](THEME_TEXT_ID_MIGRATION.md). `python3 tools/layout_editor.py` also reached `READY Dashboard Java touch runtime: showing=true, canvas=800x480` when launched, but this smoke invocation was stopped at the 30-second timeout; it is not counted as a passing interactive-session check.

The supported local JDK did not accept Java 7 target (the prior error was `Target option 7 is no longer supported`); the curated `scripts/test.py` host suite passed with Java 8 compatibility flags. No Java 7, Android/APK, device, or vehicle verification is claimed. An existing working draft held only in process memory is not captured by the migration tool or a disk backup.

## 현재 상태

저장 스키마와 공통 조회에서 역할 키를 제거했고, 화면 틀·F1·전체 조망·그래프의 일부 텍스트를 명시적 ID로 연결했다. 미디어 알림은 화면 틀 공통 설정을 따른다. 에디터는 연결된 일부 항목에 속성별 적용값·출처와 데스크톱 글꼴 로더가 보고한 파일·대체 여부를 표시한다. 실제 기기에서 같은 글꼴 파일이 로드되는지 확인한 것은 아니다.

게이지 카드에는 신호와 별개인 고유 ID를 부여하고 설정 화면의 위치 교환과 로컬 저장·복원에 연결했다. 같은 신호를 쓰는 카드도 구분하며, 신호 변경 시 ID를 유지한다. 기존 설정에는 최초 로드 시 현재 카드 순서대로 ID를 부여하고 다음 저장부터 함께 기록한다. 게이지 제목·값·단위·최소/최대 눈금은 두 렌더러와 스튜디오에 연결했으며, 화면·게이지 모양·인스턴스·항목 순서로 상속한다. 현재 스튜디오는 사용자 기기의 카드 선택 상태를 알지 못하므로 카드별 실제 최종 출처는 표시하지 않는다.

그래프는 인스턴스 ID와 개별 텍스트를 연결하고 ID를 저장한다. 기간 버튼과 축 눈금은 위치 번호 대신 기간·최대·중간·최소·시작·현재 등 의미 ID를 사용한다. 이전 `graphs.slot.0`~`2` 설정은 해당 시점의 첫 번째~세 번째 카드 ID로 이전해야 한다. `tools/migrate_graph_text_ids.py --check 파일...`로 확인하고 `--apply`로 실행하면 원본 바이트 백업을 만든 뒤 변환한다. 이전 숫자 기반 기간·눈금 ID도 함께 이전하며, 같은 새 ID에 다른 설정이 있으면 중단한다. 실행 중인 스튜디오의 메모리 초안은 이 도구가 확인하거나 변경하지 않는다. 현재 저장소의 테마 파일에는 이전 그래프 ID가 없다.

퍼포먼스 화면은 상단·엔진·기어·속도·온도·페달·가속도·배터리·타이어 항목을 연결했다. 합쳐져 있던 배터리와 조향각의 값·단위 및 타이어 제목·단위는 각각 측정해 그린다. 진단의 탭·패널 제목·표 머리글과 주요 행을 연결했고, 내비·CarPlay 안내문과 버튼, 조명 스위치의 제목·값·선택지 및 수신 횟수·경과도 개별 항목으로 분리했다. 설정 화면의 행과 제목도 명시적 ID를 전달한다. 다만 정적 ID 검사는 동적 분기를 포함한 전체 Canvas 호출의 완전한 연결을 증명하지 않는다. 전체 조망 인스턴스의 실제 선택 신호는 데스크톱에서 알 수 없어 적용값을 추측하지 않고 안내한다. 스튜디오는 개별 텍스트의 크기 설정 옆에 현재 미리보기 프레임에서 공간 맞춤 후 기록한 크기를 표시한다. 이 값은 현재 화면·샘플 데이터에 따른 Canvas 변환 전 논리 px이며 실제 기기의 물리 픽셀 크기가 아니다. 해당 프레임에 기록이 없으면 크기를 표시하지 않는다. 계측은 스튜디오에서만 켜진다. 실제 기기 검증도 남았다. 이전된 기존 테마의 미커밋 초안은 변환 전 별도 백업이 확인되지 않아 완전한 복구본이 있다고 볼 수 없다. 기존 실행 창을 유지한 채 별도의 스튜디오 인스턴스를 실행한 적이 있으며, 이는 전체 규격의 완성과 실제 기기 검증을 뜻하지 않는다.

설정의 UI 섹션 제목과 순서 안내·오류 문구, 미디어 버튼 텍스트 및 빈 앨범 아이콘을 추가로 연결했다. 미디어 알림의 크기 조회도 글꼴 및 굵기와 같은 화면 틀 상속 경로를 사용한다. 배경화면 이름과 선택 표시는 설정 공통 → 배경화면 항목 공통 → 각 배경화면의 이름 또는 선택 표시 순서로 속성별로 상속한다. 에디터는 실제 테마 카탈로그의 ID와 이름을 사용하며 저장 ID에는 카탈로그 ID의 SHA-256을 사용한다. 실행 중이던 스튜디오의 임시 자산 사본은 `/private/tmp/dashboard-layout-editor-preserved-20261124`에 복사해 보존했다. 이 사본은 해당 시점의 디스크상 초안이며, 메모리에서 아직 디스크에 반영되지 않은 값까지 포함한다고 보장하지 않는다.

호스트 통합 검사는 실제 `DashboardView`가 기록한 텍스트 ID를 같은 테마의 스튜디오 편집 항목과 대조한다. Original·F1-2·중복 카드 시험 테마, JS·JS N·PD 프로필의 수신·만료 샘플을 사용하고, JS에서는 사용 가능한 전체 조망 신호, 12개 게이지의 세 가지 모양, 진단 탭과 차량 진단 두 페이지, 설정 목록의 위·아래, 재생 중인 미디어 바를 추가로 그린다. 타이어와 DCT 카드에서 빈 라벨은 그리기와 계측에서 제외한다. 이 검사는 시험한 분기의 연결을 확인하며 모든 가능한 앱 상태나 기기 화면을 대표하지 않는다. Android 17 API와 OEM 컴파일 전용 선언을 이용한 Java 7 소스 컴파일도 통과했다. 이는 APK 설치나 기기에서의 실행 검증과는 별개다.

## 확인된 미해결 충돌

테마가 개별 카드를 선언한 전체 조망의 표시 항목과 순서 화면은 카드 ID를 함께 표시하며, 선택 상태와 순서를 ID와 신호의 쌍으로 저장한다. 같은 신호의 카드도 각각 선택할 수 있으며 숨긴 카드의 신호는 별도 저장해 다시 표시할 때 복원한다. 기존 신호 전용 설정은 각 신호에 해당하는 카드가 정확히 하나씩 있을 때만 카드 ID로 이전해 별도 키에 저장한다. 중복·누락 등으로 대응이 불명확하면 원래 신호 저장값을 그대로 두고 기본 카드를 사용한다. 이 경우 전체 조망 설정의 `기존 설정 이전`에서 과거 신호를 순서대로 확인하고 각각 연결할 카드 또는 건너뛰기를 직접 선택한다. 모든 선택을 마치기 전 취소하면 저장하지 않으며, 이전 중 원본이나 테마가 바뀌어도 저장하지 않는다. 이전 후에도 기존 신호 저장값은 보존한다. 기존 ID 저장값이 손상된 경우에는 신호 저장값으로 임의 복구하지 않는다. 생산 `DashboardView`의 호스트 테스트에서 중복 카드 선택과 수동 이전·취소·재생성·복원을 검증했으며 실제 기기 검증은 남았다.

Original 전체 조망은 52단위 메뉴와 그 아래 간격을 반영해 카드 시작점을 콘텐츠 클립 아래에 둔다. 직접 렌더러를 호출하는 경로도 확장 미디어 영역을 계산하도록 정리했다. 호스트 렌더링 검사에서 전체 조망의 강조선과 확장 미디어 상태의 F1 기어 카드 색상을 확인했다. 기기 화면 검증은 남았다.
