# 모바일 UI 전환용 프론트 브랜치 준비

기존 작업을 보존하고 최신 develop을 병합한 뒤, 검증한 feat/kjh에서 feat/kjh-mobile-app-ui를 분기한다. 기존 feat/kjh와 이름이 충돌하지 않도록 사용자가 선택한 이름을 사용한다. 새 브랜치는 로컬에만 만든다. 모바일 UI 구현은 이번 작업에 포함하지 않는다.

## 진행 과정

1. 기능명세서와 기존 작업 기록 9개를 [1505965](https://github.com/wuxiaMate/learning-mate/commit/1505965)로 커밋하고 origin/feat/kjh에 푸시했다. 기존 Markdown 줄바꿈용 공백 2개는 보존했다.
2. 원격 develop을 갱신하고 [238da8a](https://github.com/wuxiaMate/learning-mate/commit/238da8a)를 feat/kjh에 병합했다. [7f7d0e0](https://github.com/wuxiaMate/learning-mate/commit/7f7d0e0)에서 충돌 없이 합동 수련방의 영상 공유, 녹화 및 Python 카메라 분석 관련 변경을 가져왔다.
3. origin/develop이 병합 커밋의 조상이며 frontend, backend, tools의 내용이 원격 develop과 같은지 확인했다. 병합 구간의 git diff --check도 통과했다. 프로젝트 소스와 테스트를 직접 수정하지 않았다. 이 README만 작성했으며 파일 이동과 삭제는 없다.

## 검증

| 검사 | 결과 |
| --- | --- |
| 백엔드 | Java 21, 임시 MySQL 8.4에서 mvnw.cmd -o clean package 성공. 178건 통과, 실패·오류·제외 0건. 임시 컨테이너 종료 |
| 프론트 | Node 22.22.0에서 npm run test:unit 110건 통과, npm run build 성공. 일부 개발 의존성의 Node 버전 경고와 LiveKit 번들 570.31 kB 경고 확인. Node 24.22.3에서 Oxlint, ESLint 통과 |
| Chrome | 배포 빌드의 [수련방 테스트](../../frontend/e2e/rooms.spec.js#L390) 11건 중 10건 성공. 방 설정 저장 1건은 두 차례 실패. 별도 5회 반복에서 3회 성공, 2회 실패 |
| Python | phone_use.py와 room_worker.py 구문 검사 통과. 실제 LiveKit 송출, 녹화, 영상 분석 연동과 전체 E2E는 미실행 |

### 기존 방 이름 저장 검사

병합 전 1505965를 별도 폴더에 풀어 동일한 Chrome 검사에서 이전 방 이름이 PATCH 요청에 담기는 현상을 재현했다. [설정 폼](../../frontend/src/components/panels/RoomSettingsForm.vue)의 열림 이벤트에서 입력값을 초기화한다. 저장소 밖의 테스트 사본에서 기존 이름이 표시된 뒤 입력하도록 기다리면 병합 후 빌드에서 11건 모두 통과했다. 원본 테스트에는 간헐적 실패가 남아 있다. 이번 병합에서 새로 발생한 문제로 볼 근거가 없어 분기했다.

## 기존 작업 커밋에 포함한 파일

- `docs/project plan/LearningMate_기능명세서_v1.2.xlsx`
- `work-log/2026-12-14-개발-브랜치-병합-버그-검사/README.md`
- `work-log/2026-12-14-공통-기능-번호-정리/README.md`
- `work-log/2026-12-14-백엔드-포트폴리오-면접-템플릿-설계/README.md`
- `work-log/2026-12-14-백엔드-포트폴리오-면접-템플릿-설계/퀘스트-보상-수령.md`
- `work-log/2026-12-14-백엔드-포트폴리오-면접-템플릿-설계/템플릿.md`
- `work-log/2026-12-14-백엔드-포트폴리오-면접-템플릿-설계/학습목록.md`
- `work-log/2026-12-15-공통-시간-날짜-규칙-노션-정리/README.md`
- `work-log/2026-12-15-담당-기능-노션-면접-자료-작성/README.md`
- `work-log/2026-12-15-십이월-십사일-노션-작업일지-작성/README.md`

## 원격 develop에서 병합한 파일

[병합 전후 비교](https://github.com/wuxiaMate/learning-mate/compare/1505965..7f7d0e0)

- `backend/src/main/java/com/wuxiamate/room/controller/RoomAnalysisController.java`
- `backend/src/main/java/com/wuxiamate/room/service/RoomLiveKit.java`
- `backend/src/main/java/com/wuxiamate/room/websocket/RoomSignalHandler.java`
- `frontend/e2e/room-live.spec.js`
- `frontend/package-lock.json`
- `frontend/package.json`
- `frontend/src/components/panels/TogetherJoinPanel.vue`
- `frontend/src/components/panels/TogetherRoomPanel.vue`
- `frontend/src/stores/__tests__/roomMedia.spec.js`
- `frontend/src/stores/roomMedia.js`
- `tools/phone-use/.env.example`
- `tools/phone-use/compose.room.yml`
- `tools/phone-use/phone_use.py`
- `tools/phone-use/requirements.txt`
- `tools/phone-use/room-requirements.txt`
- `tools/phone-use/room_worker.py`
