# Documentation / 문서 안내

현재 소스는 JS 전용입니다. JSN·PD 화면은 2026-12-25에 소스에서 제거했으며, 기존 JSN 설치기와 관련 문서는 이전 배포본을 위해 남겨 두었습니다. 프로젝트 정본과 포팅 근거는 연결된 로컬 `@memory`에 있고, 비공개 연구 기록과 차량 자료가 있어 이 공개 저장소에는 포함되지 않습니다. 저장소만 사용할 때는 아래 문서를 기준으로 합니다.

[English home](../README.md) · [한국어 홈](../README_ko.md)

For the existing JSN app, this guide covers compatibility, ADB, installation, and entry shortcuts. Those instructions do not establish JS support. Upstream documentation and paths are retained. The local `@memory` research corpus is private and is not required to use this repository.

## Install and use / 설치·사용

| Step | English | 한국어 |
| --- | --- | --- |
| 01 · Supported target and verified behavior | [Status](STATUS.md) | [확인 범위](STATUS.md#한국어) |
| 02 · ADB, engineering mode and USB — upstream JSN baseline | [Connection](ADB_EN.md) | [연결](ADB.md) |
| 03 · Install, update, uninstall and recover — upstream JSN baseline | [Installation](INSTALL_EN.md) | [설치·복귀](INSTALL.md) |
| 04 · Open apps and configure shortcuts | [My Apps](MY_APPS.md), [Quick entry](QUICK_ENTRY.md) | [내 앱](MY_APPS_ko.md), [바로가기](QUICK_ENTRY_ko.md) |
| 05 · Choose a display language | [Languages](LANGUAGES.md) | [언어](LANGUAGES.md#한국어) |
| Optional · Exact-build OEM menu entry | [Menu entry](MENU_ENTRY.md) | [OEM 메뉴](MENU_ENTRY_ko.md) |

[Detailed limitations / 상세 한계](LIMITATIONS.md) · [Release history / 배포 기록](RELEASE.md) · [Signing and dependencies / 서명·의존성](../NOTICE.md)

## Development and project records / 개발·프로젝트 기록

| Document | Purpose / 용도 |
| --- | --- |
| [Screen work guide](ENGINE_WORK_GUIDE.md) | Where to change screens and themes, and how to check them / 화면·테마를 고치는 위치와 확인 방법 |
| [Build and test](BUILD.md) | Public build prerequisites and commands / 공개 빌드의 준비와 명령 |
| [Common display settings](common_display_settings.md) · [Media bar](media_bar.md) | Shared display, media controls and verification limits / 공통 화면·미디어 제어·검증 한계 |
| [Performance page](PERFORMANCE.md) | Optional page behavior and host previews / 선택형 화면과 호스트 미리보기 |
| [JS lighting signal plan](JS_LIGHTING_SIGNAL_PLAN_20261121.md) | Switch-state and lamp-flag decoding, implementation scope, and verification limits / 조명 스위치·램프 비트 디코딩과 검증 범위 |
| [Theme engine v3](theme_engine_v3.md) | Current theme file, inheritance, layout and input contract / 현재 테마 파일·상속·배치·입력 규격 |
| [Widget renderer inventory](widget_renderer_inventory.md) | Existing renderer-to-widget role mapping and migration verification requirements / 기존 renderer의 위젯 역할 대응과 전환 검증 요구사항 |
| [Layout Studio typography requirements](LAYOUT_STUDIO_TYPOGRAPHY_SPEC_20261123.md) | Typography contract; host/editor implementation and device verification scope / 타이포그래피 규격, 호스트·에디터 구현과 기기 검증 범위 |
| [Theme text-ID migrations](THEME_TEXT_ID_MIGRATION.md) | CLI safety, recovery limits and host fixture coverage / CLI 안전성·복구 한계·호스트 fixture 검사 |
| [Theme creation questionnaire](THEME_CREATION_QUESTIONNAIRE.md) | Theme review against the v3 contract / v3 규격에 따른 테마 검수 질문 |
| [Theme implementation record](THEME_ENGINE_IMPLEMENTATION_20261117.md) · [Material Auto](MATERIAL_AUTO_THEME_IMPLEMENTATION_20261119.md) | Dated implementation and host-check records / 날짜별 구현·호스트 검사 기록 |
| [Experiments](../experimental/README.md) | Source and status of local experiments / 로컬 실험의 소스와 상태 |
| [Installation audit](INSTALL_AUDIT.md) | Historical v9 entry-point findings / v9 진입점 감사 이력 |

Detailed research, vehicle evidence, and diagnostic procedures are maintained in the connected private project-memory workspace under its research and documents indexes. Those records are not part of the public checkout. Use [STATUS.md](STATUS.md) for current public verification; dated records do not establish later device or vehicle behavior.

연구·차량 근거·진단 절차는 연결된 비공개 프로젝트 메모리의 연구·문서 색인에서 관리하며 공개 checkout에는 포함하지 않습니다. 공개 확인 범위는 [STATUS.md](STATUS.md#한국어)를 기준으로 합니다. 날짜가 붙은 기록은 이후 기기나 실차 동작을 입증하지 않습니다.
