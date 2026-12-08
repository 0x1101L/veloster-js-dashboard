# 레이아웃 스튜디오 에이전트 운영 안내

사용자가 열어 둔 JS 체크아웃에서 명령을 실행합니다. Finder와 CLI로 연 세션 모두 체크아웃의 `logs/studio/`에 표준 출력과 오류를 시각과 함께 기록합니다. Git은 이 폴더를 제외합니다.

## 최근 로그와 실시간 로그 읽기

    # 최근 세션의 로그 경로
    python3 studio/layout_editor.py --log-path

    # 최근 로그의 마지막 80줄
    studio_log="$(python3 studio/layout_editor.py --log-path)" && tail -n 80 "$studio_log"

    # 별도 터미널이나 백그라운드 세션에서 새 출력 읽기
    python3 studio/layout_editor.py --follow-logs

`--follow-logs`는 실행할 때 선택한 파일 하나의 마지막 40줄부터 보여줍니다. 스튜디오를 다시 실행하거나 프로젝트를 바꾸면 경로를 확인하고 읽기 명령을 다시 실행합니다. 여러 창이 열려 있으면 로그 파일의 시작 시각을 비교하세요. 읽기를 마칠 때는 로그를 읽는 프로세스만 종료합니다.

로그가 없다면 현재 체크아웃에서 스튜디오를 열었는지 확인하세요. GUI가 뜨기 전에 실패했다면 Finder 런처 로그인 `~/Library/Logs/JS Dashboard Layout Studio/launcher.log`를 확인합니다.

## 캡처와 렌더러 문제의 단서

| 로그에서 찾을 문구 | 확인할 내용 |
|---|---|
| `READY Dashboard` | 창 표시 여부, 엔진, 캔버스 크기 |
| `Studio render engine` | 선택한 엔진 |
| `Studio capture created` | 캔버스를 이미지로 만든 시각과 크기 |
| `Studio capture copied to clipboard` | 복사 호출 성공. 대상 앱에서의 붙여넣기는 별도 확인 |
| `Studio capture saved` | 저장 경로. 파일 존재와 PNG 디코딩 확인 |
| `Studio capture save failed` 또는 `Studio clipboard copy failed` | 실패 시각과 표준 오류 |

재현할 때는 캡처 전후의 시각, 테마, 엔진과 오류를 함께 기록합니다. 캡처 생성, PNG 저장, 붙여넣기는 각각 확인한 범위대로 보고합니다. 사용자가 조작 중인 창이나 일반 클립보드는 먼저 현재 상태를 확인하세요.

화면 사용 방법은 [스튜디오 사용 설명서](studio_user_guide.md)에 있습니다.
