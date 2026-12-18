# develop 병합과 퀘스트·수련방·타임랩스 회귀 검사

2026-12-14 · `feat/kjh` · `ce6bdaf` → `7f14541`

## 목적과 범위

병합된 [PR #25](https://github.com/wuxiaMate/learning-mate/pull/25)와 [PR #26](https://github.com/wuxiaMate/learning-mate/pull/26)이 함께 동작하는지 확인했다. 작업 트리가 깨끗한 상태에서 원격을 갱신했다. 로컬 전용 커밋이 없어 `git merge --ff-only origin/develop`으로 4개 커밋을 가져왔다. 병합 충돌은 없었다. 마지막 확인 시 원격 develop과 현재 HEAD가 일치했다.

검사 범위에서 소스와 테스트 원본은 수정하지 않았다. 이번에 직접 추가한 파일은 [이 기록](README.md)뿐이다. 추가 재현에는 저장소 밖의 임시 Playwright 설정과 테스트 사본, 가짜 카메라를 사용했다. 커밋과 원격 푸시는 하지 않았다.

## 확인한 문제

### 1. 높음 · 다운로드가 거부된 영상이 경고 없이 삭제됨

[DeviceTimelapse.vue](../../frontend/src/components/panels/DeviceTimelapse.vue#L45)에서 PC용 다운로드 링크를 클릭한 직후 `onExport()`를 호출한다. [timelapse.js](../../frontend/src/lib/timelapse.js#L183)는 이 표시가 있는 영상을 삭제 경고 대상에서 제외한다. 기능명세서 FC-TR-120-020, FC-TR-120-021에 영향을 준다.

1. Chrome의 Playwright 컨텍스트에서 `acceptDownloads: false`로 다운로드를 차단하고 타임랩스를 촬영한 뒤 출관했다.
2. ‘기기에 저장’을 실행했다. 다운로드 실패를 확인했는데도 IndexedDB의 해당 영상은 `exported = true`였다.
3. 그보다 최근 영상 9개를 테스트 데이터로 채웠다. 다시 촬영하고 출관하자 경고 없이 첫 영상이 사라졌다. 남은 영상은 10개였다.

권장 수정은 다운로드 요청과 저장 확인을 구분하는 것이다. 브라우저에서 실제 저장 여부를 확인할 수 없는 경우에는 삭제 전 경고를 유지한다. 성공·차단·취소 후 각각 보관 한도를 넘기는 회귀 검사를 추가한다.

### 2. 중간 · 보관 결정을 미루면 한도 계산에서 빠진 촬영 데이터가 누적됨

[timelapse.js](../../frontend/src/lib/timelapse.js#L153)의 한도 계산은 완성된 영상과 현재 생성할 영상만 합산한다. 승인 대기 상태로 반환되면 `clearFrames`가 실행되지 않는다. [수련 상세](../../frontend/src/components/panels/DeviceTimelapse.vue#L83)에는 기존 영상을 삭제하고 새 영상을 보관하는 선택지만 있다.

1. 미저장 영상 10개가 있는 브라우저에서 촬영 후 출관했다.
2. 삭제를 승인하지 않고 연무장으로 나가 새로고침했다. 새 수련으로 같은 과정을 한 번 더 반복했다.
3. IndexedDB에 완성 영상 10개와 별개로 두 회차의 원본 프레임 5,352바이트가 남았다. 짧은 가짜 카메라 입력으로 회차별 누적을 확인했다. 실제 500MB 초과까지 채우지는 않았다.

권장 수정은 대기 중인 프레임을 용량에 포함하고, 사용자가 새 촬영분을 명시적으로 폐기하거나 나중에 보관할 수 있게 하는 것이다. 보관 여부를 결정하기 전에 원본을 임의 삭제하지 않는다.

### 3. 테스트 · 설정 항목 기대값 누락

[settings.spec.js 146행](../../frontend/e2e/settings.spec.js#L146)은 ‘순공 기준’, ‘내 계정’만 기대한다. 실제 순서는 ‘순공 기준’, ‘타임랩스’, ‘내 계정’이다. 임시 사본에서 기대 목록만 변경하자 하루 목표 변경, 통계 반영, 새로고침 후 저장 상태 확인까지 통과했다. 원본 테스트에는 실패가 남아 있다.

## 검증 결과

| 대상 | 방법과 결과 |
| --- | --- |
| Git | `git diff --check ce6bdaf..HEAD` 및 `git diff --exit-code origin/develop HEAD` 통과 |
| 백엔드 | Java 21, 테스트 전용 MySQL 8.4 포트 13317, `mvnw.cmd -o clean package` 178건 성공, 실패·오류·제외 0건 |
| 프론트엔드 | Node 22.22.0, `npm run test:unit` 109건 성공. `npm run build`, `oxlint .`, `eslint .` 성공. 자동 수정 옵션 제외 |
| 개발 모드 브라우저 | localhost 별도 포트에서 전체 Playwright 87건 통과, 설정 1건 실패, 기본 제외 127건. 타임랩스 촬영·일시정지·보관·재생·검색 검사 통과 |
| 배포 빌드 브라우저 | 127.0.0.1에서 84건 통과, 4건 실패, 127건 제외. 설정 외 3건은 localhost를 명시한 인증 검사 2건과 개발 전용 카메라 생략 검사 1건이다. 세 건 모두 localhost 개발 환경에서 통과 |
| 별도 통합 검사 | 기본 제외 중 5건을 실제 Spring 서버와 새 MySQL 8.4 포트 13319에서 실행해 모두 통과했다. V1~V21을 새로 적용했다. 두 기기의 퀘스트 수령·중복 방지·타 계정 분리와 합동 수련방 초대·영상·순공·공지 동기화, 로그인·로그아웃, 소셜 인가 주소 생성, 잘못된 콜백 거절을 확인했다. 임시 서버와 DB 컨테이너 종료 |
| 미실행 | 와이어프레임 캡처 76건과 시안 비교 46건 |
| 추가 재현 | 배포 빌드에서 설정 테스트 기대값 보정 사본 1건 통과. 다운로드 거부 후 무경고 삭제, 승인 대기 원본 누적을 각각 별도로 재현 |

## 원격에서 반영된 파일

[병합 전후 비교](https://github.com/wuxiaMate/learning-mate/compare/ce6bdaf...7f14541) · 타임랩스 관련 13개 파일. 이동·삭제 없음.

| 구분 | 파일 |
| --- | --- |
| 추가 | [frontend/e2e/timelapse.spec.js](../../frontend/e2e/timelapse.spec.js) |
| 추가 | [frontend/src/components/panels/DeviceTimelapse.vue](../../frontend/src/components/panels/DeviceTimelapse.vue) |
| 변경 | [frontend/src/components/panels/RecordSession.vue](../../frontend/src/components/panels/RecordSession.vue) |
| 변경 | [frontend/src/components/panels/RecordsPanel.vue](../../frontend/src/components/panels/RecordsPanel.vue) |
| 변경 | [frontend/src/components/panels/RoundDetail.vue](../../frontend/src/components/panels/RoundDetail.vue) |
| 변경 | [frontend/src/components/panels/SettingsPanel.vue](../../frontend/src/components/panels/SettingsPanel.vue) |
| 추가 | [frontend/src/components/panels/TimelapseSetting.vue](../../frontend/src/components/panels/TimelapseSetting.vue) |
| 변경 | [frontend/src/components/yard/SessionBar.vue](../../frontend/src/components/yard/SessionBar.vue) |
| 추가 | [frontend/src/lib/timelapse.js](../../frontend/src/lib/timelapse.js) |
| 추가 | [frontend/src/lib/timelapse.spec.js](../../frontend/src/lib/timelapse.spec.js) |
| 추가 | [frontend/src/lib/timelapseSearch.js](../../frontend/src/lib/timelapseSearch.js) |
| 추가 | [frontend/src/lib/timelapseWebm.js](../../frontend/src/lib/timelapseWebm.js) |
| 변경 | [frontend/src/stores/training.js](../../frontend/src/stores/training.js) |
