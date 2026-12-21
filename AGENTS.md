# LearningMate 작업 규칙

## 작업 순서

1. 작업을 요청받으면 변경에 착수하기 전에 사용자에게 작업 범위, 진행 순서, 확인 방법을 먼저 설명한다.
2. 계획한 순서대로 작업한다. 검증 결과나 진행에 영향을 주는 변경 사항은 작업 중에 공유한다.
3. 작업을 마치면 변경 파일, 변경 내용, 검증 결과를 사용자에게 바로 알린다.

## 작업 기록

- `work-log/` 폴더는 쓰지 않는다. 작업 기록 문서를 새로 만들거나 기존 기록을 갱신하지 않는다.
- `work-log/`는 `.gitignore`에 들어 있다. 어떤 경우에도 커밋하지 않는다.

## 테스트 코드

테스트 코드는 각자 로컬에서만 쓰고 깃에는 항상 올리지 않는다. `.gitignore`가 이를 막도록 잘 작성하고 유지한다.

- 깃에 올리지 않는 것
  - 백엔드: `src/test/` 아래 전체, `application-test.yml`
  - 프론트: `__tests__/`, `*.spec.js`, `*.test.js`, `e2e/`, `src/test-setup.js`, `vitest.config.*`, `playwright.config.*`, 테스트 결과 폴더(`test-results/`, `playwright-report/`, `coverage/`)
  - Python: `test_*.py`, `*_test.py`, `tests/`
- 테스트 파일이나 테스트 도구를 새로 추가할 때는 같은 작업에서 루트 `.gitignore`의 "테스트 코드" 묶음에 경로나 패턴을 먼저 추가한다. 이미 있는 패턴으로 제외되는지도 확인한다.
- 커밋 전에 `git status`와 `git diff --cached --name-only`로 테스트 파일이 스테이징되지 않았는지 확인한다. 테스트 파일이 보이면 커밋하지 않고 `.gitignore`부터 고친다.
- 이미 추적 중인 테스트 파일을 발견하면 `git rm --cached`로 추적을 해제한다. 로컬 파일은 지우지 않는다.
- `git add -f` 같은 강제 추가로 ignore를 우회하지 않는다.
