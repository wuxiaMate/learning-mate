# LearningMate 모바일 앱 화면 전환

2026-12-17 · `feat/kjh-mobile-app-ui` · 전환 기준 `bc1be23`

[실제 Vue 화면 76장과 목차](화면/index.html) · [전환 전 연무장](전환-전-연무장.png) · [전환 계획](../2026-12-17-프론트-모바일-앱-전환-계획/README.md) · [실행과 테스트 방법](../../frontend/README.md)

| 연무장 | 수련 선택 | 일정 |
| --- | --- | --- |
| ![연무장](화면/01-입구와-연무장/02-연무장.webp) | ![수련 선택](화면/01-입구와-연무장/06-수련-선택.webp) | ![일정](화면/01-입구와-연무장/03-수련-현황.webp) |

## 목적과 범위

하나의 Vue 앱에서 휴대폰 크기와 PC의 중앙 세로 화면을 함께 제공한다. 기준 화면은 390 × 844이며 너비는 최대 450px이다. 사용자와 합의한 확인 범위는 Chrome과 WebKit의 모바일 브라우저 환경까지다. 앱 패키징, 실제 Android와 iOS 기기, 네이티브 WebView와 배포는 별도 작업이다.

## 단계별 결과

| 단계 | 구현과 확인 내용 |
| --- | --- |
| 0. 기준선 | 기존 커밋을 별도 경로에 풀어 비교했다. 기준 실행에서 87건이 통과했고 방 설정 저장과 운기 조식 2건이 실패했다. 두 오류는 수정 후 재검사를 통과했다. |
| 1. 공통 화면 | 모든 라우트에 같은 컨테이너와 안전 영역을 사용한다. 화면 전체 패널과 중첩 대화상자는 각자의 본문을 스크롤한다. |
| 2. 홈과 탐색 | 상단에 무인 상태와 설정, 건물에 합동 수련방, 영물에 질문을 연결했다. 하단은 일정·기록·통계·수련·퀘스트·랭킹·영웅담 순서다. 수련은 두 가지 모드를 고르는 창으로 열린다. |
| 3. 수련 | 두 모드의 준비, 카메라 권한 거절과 재연결, 일시정지, 재개, 출관, 저장과 복구를 확인했다. 직전 창의 닫기 이벤트가 새 창까지 닫던 문제를 막았다. |
| 4. 일정 | 현황판과 오늘 계획, 시험을 통합했다. 주간표와 달력, 겹침·반복 편집, 과목·시험, 자격 검색과 학습 에이전트를 확인했다. 모바일 시간표는 탭과 스크롤을 구분한다. |
| 5. 기록과 통계 | 기록 찾기와 상세, 편집, 주간·월간·기간 통계, 영상 저장과 삭제를 확인했다. 구간 데이터가 들어온 뒤 회차의 초점과 위치를 복원한다. |
| 6. 성장과 보상 | 초상에서 성장 화면을 열고 퀘스트 수령 후 상단 내공과 승급을 확인했다. 실제 서버에서 다른 계정과 중복 수령을 검사했다. 영웅담은 세로로 읽는다. |
| 7. 합동 수련방 | 방 이름 입력이 늦은 초기화로 사라지던 문제를 고쳤다. 초대 로그인, 영상 동의, 제어 소켓 재연결, 영상 재구독, 공지, 순공, 자리 유지와 명시적 퇴장을 확인했다. |
| 8. 인증과 설정 | 가입, 문파 선택, 약관, 정책, 콜백, 계정 관리와 로그아웃을 공통 화면에 맞췄다. 취소한 로그아웃의 늦은 조회 결과가 새 확인창에 영향을 주지 않게 했다. |
| 9. 인수 확인 | PC 전용 메뉴와 대체된 그림을 정리했다. 작은 화면에서 절기 장식의 가로 넘침, 추천 과목 제목 줄바꿈, WebKit의 과목 등록·버튼 초점 문제를 수정했다. |

## 검증 결과

| 확인 방법 | 결과 |
| --- | --- |
| Node.js 24, Vite 배포 빌드, Oxlint, ESLint, Git 공백 검사 | 통과. LiveKit의 별도 번들 570.31kB에 대해 Vite 크기 경고가 남는다. |
| Vitest | 12개 파일 110건 통과 |
| Chrome PC와 모바일 | 각각 기본 기능 101건 통과. 각 실행에서 제외된 별도 조건 105건은 화면 검사 100건과 실제 서버 검사 5건으로 따로 실행했다. |
| WebKit 모바일 | 인증, 설정, 과목, 시험, 일정, 기록, 통계, 연무장, 퀘스트, 수련방, 모바일 회귀 검사 82건 통과 |
| Vite 배포 빌드 미리보기 | Chrome 모바일 인증과 모바일 회귀 검사 21건 통과 |
| 화면 검사 | 와이어프레임 76장과 목차 1건, Vue 비교 캡처 23건 통과. 별도로 목차의 76장 모두 390 × 844로 디코딩하고 앞뒤 이동과 닫기를 확인했다. |
| Spring Boot와 MySQL 8.4 | 격리된 테스트 DB에서 Maven clean package와 178건 통과 |
| 실제 서비스 연동 | Spring, MySQL, Redis, LiveKit, Egress, Python 영상 분석 프로세스를 연결했다. 인증 3건, 퀘스트 1건, 두 브라우저 수련방 1건 통과. 생성된 MP4의 첫 프레임을 OpenCV로 읽었다. 테스트용 컨테이너와 볼륨은 종료 후 정리했다. |

- 320 × 568, 360 × 740, 390 × 844, 430 × 932, 768 × 1024, 1920 × 1080, 가로 568 × 320에서 화면 폭, 홈의 주요 버튼 10개와 각 진입점을 확인했다. 편집 도중 740 × 360과 360 × 326으로 바꾸어 입력과 저장 버튼 접근을 확인했다. 주간표와 시간표는 내부 스크롤을 허용한다.
- 네트워크 차단과 복귀, 화면 가림 이벤트, 브라우저 뒤로가기를 재현했다. 화면이 가려질 때 진행 중인 요청과 같은 이벤트가 재전송될 수 있다. 동일 ID의 내용과 저장된 결과를 검사하도록 보강하고 별도로 5회 반복했다. 매번 일시정지와 재개가 두 쌍이고 순공 20초가 한 번만 저장됐다.
- 영상 분석 안내가 한 차례 제한 시간 안에 오지 않았다. 조건을 바꾸지 않고 재실행해 안내와 재연결, 영상 끄기 후 트랙 종료까지 확인했다. 카메라 입력은 가상 영상이며 Windows용 WebKit에는 미디어 API가 없어 해당 브라우저에서 미지원 안내와 개발 모드의 카메라 없는 수련을 확인했다. 영상과 타임랩스는 Chrome에서 검사했다.
- 소셜 인증은 모의 콜백, 실제 서버의 인증 URL과 위조 콜백 거절, 로컬 테스트 계정의 로그인·로그아웃까지 확인했다. 외부 서비스의 개인 계정 로그인, 실물 키보드와 기기 잠금, OS 공유 시트는 별도 확인 대상이다. 화면 비교는 현재 Vue 화면과 기존 브랜치의 연무장을 사용했다. 외부 PC 원본 HTML은 사용하지 않았다.
- 서버 API와 저장 형식은 그대로다. 기존 학습 에이전트의 일정 일괄 등록은 초안 안내까지만 구현되어 있다. 이번 변경에서 서버 일괄 등록을 추가하지 않았다.

## 파일과 경로

실행 화면은 이 폴더의 [화면 목차](화면/index.html)와 하위 폴더에 보관한다. 기존 Wireframe 버전은 유지했다. [프론트 안내서](../../frontend/README.md)에 실행 옵션과 화면별 진입점을 갱신했다. 기능 코드의 경로 변경은 없다.

| 삭제한 경로 | 대체 경로와 이유 |
| --- | --- |
| `frontend/public/favicon.svg` | [벚꽃 PNG](../../frontend/src/assets/icons/cherry_blossom.png)로 앱 아이콘을 통일했다. |
| `frontend/src/assets/yard/camera-seat.svg` | 대기 좌석을 [카메라 PNG](../../frontend/src/assets/icons/video_camera.png)로 표시한다. |
| `frontend/src/assets/yard/spirit-fox.svg` | 기존 영물을 [PNG](../../frontend/src/assets/yard/spirit-fox.png)로 변환해 홈과 수련방에서 공유한다. |

새 아이콘은 [Microsoft Fluent Emoji](https://github.com/microsoft/fluentui-emoji)의 PNG와 [MIT 라이선스](../../frontend/src/assets/icons/LICENSE)를 사용했다. 화면 이미지는 테스트 데이터로 Vue를 실행해 캡처했다.

## 구현과 검사 파일별 기록

### 기반

| 파일별 기록 | 작업 | 역할 |
| --- | --- | --- |
| [index.html](기반/index.html.md) | 수정 | 화면 초기 배율과 안전 영역 |
| [App.vue](기반/App.vue.md) | 수정 | 모든 라우트의 공통 폭 |
| [vite.config.js](기반/vite.config.js.md) | 수정 | 개발 서버와 인증 프록시 |
| [index.css](기반/index.css.md) | 수정 | 스타일 적용 순서 |
| [mobile.css](기반/mobile.css.md) | 추가 | 세로형 앱의 화면 배치 |
| [training-yard.css](기반/training-yard.css.md) | 수정 | 수련 배경과 타이머 |
| [side-tabs.css](기반/side-tabs.css.md) | 수정 | 기능 탭과 일정표의 좁은 화면 대응 |
| [yard-features.css](기반/yard-features.css.md) | 수정 | 절기 현황판과 수련방 좌석 |

### 인증

| 파일별 기록 | 작업 | 역할 |
| --- | --- | --- |
| [gate-terms.css](인증/gate-terms.css.md) | 수정 | 로그인과 가입, 정책 읽기 |
| [SignupSectView.vue](인증/SignupSectView.vue.md) | 수정 | 문파 선택과 잠금 표시 |
| [SettingsPanel.vue](인증/SettingsPanel.vue.md) | 수정 | 로그아웃 확인과 취소 |

### 홈과 수련

| 파일별 기록 | 작업 | 역할 |
| --- | --- | --- |
| [YardView.vue](홈과-수련/YardView.vue.md) | 수정 | 연무장과 수련 화면 전환 |
| [yard.js](홈과-수련/yard.js.md) | 수정 | 패널 탐색과 복구 |
| [yardBack.js](홈과-수련/yardBack.js.md) | 추가 | 브라우저 뒤로가기 |
| [YardNavigation.vue](홈과-수련/YardNavigation.vue.md) | 수정 | 하단 메뉴 |
| [TrainingChoice.vue](홈과-수련/TrainingChoice.vue.md) | 추가 | 수련 종류 선택 |
| [CharacterStatus.vue](홈과-수련/CharacterStatus.vue.md) | 수정 | 무인 상태와 성장 |
| [SpiritPet.vue](홈과-수련/SpiritPet.vue.md) | 수정 | 영물 길잡이 |
| [petGuide.js](홈과-수련/petGuide.js.md) | 수정 | 영물의 사용 안내 |
| [ScrollPanel.vue](홈과-수련/ScrollPanel.vue.md) | 수정 | 공통 대화상자와 초점 복원 |

### 일정과 기록

| 파일별 기록 | 작업 | 역할 |
| --- | --- | --- |
| [PlanBoard.vue](일정과-기록/PlanBoard.vue.md) | 수정 | 일정 현황과 수련 시작 |
| [SchedulePanel.vue](일정과-기록/SchedulePanel.vue.md) | 수정 | 날짜와 주간표, 관련 기능 진입 |
| [StudyAgentPanel.vue](일정과-기록/StudyAgentPanel.vue.md) | 수정 | 학습 시간표 선택 |
| [SubjectField.vue](일정과-기록/SubjectField.vue.md) | 수정 | 검색 중 과목 등록 |
| [RecordsPanel.vue](일정과-기록/RecordsPanel.vue.md) | 수정 | 기록 탐색 |
| [RecordSession.vue](일정과-기록/RecordSession.vue.md) | 수정 | 회차 상세 복귀 |

### 합동 수련방

| 파일별 기록 | 작업 | 역할 |
| --- | --- | --- |
| [RoomSeatAvatar.vue](합동-수련방/RoomSeatAvatar.vue.md) | 수정 | 좌석별 영상과 상태 표시 |
| [RoomSettingsForm.vue](합동-수련방/RoomSettingsForm.vue.md) | 수정 | 방장 설정 편집 |

### 검증

| 파일별 기록 | 작업 | 역할 |
| --- | --- | --- |
| [playwright.config.js](검증/playwright.config.js.md) | 수정 | 브라우저 구성 |
| [mobile.spec.js](검증/mobile.spec.js.md) | 추가 | 모바일 회귀 검사 |
| [support.js](검증/support.js.md) | 수정 | 공통 화면 이동과 테스트 데이터 |
| [backend-integration.spec.js](검증/backend-integration.spec.js.md) | 수정 | 실제 로그인과 로그아웃 |
| [exams.spec.js](검증/exams.spec.js.md) | 수정 | 시험 목록 빈 상태 |
| [references.spec.js](검증/references.spec.js.md) | 수정 | 예시 화면 접근 |
| [rooms.spec.js](검증/rooms.spec.js.md) | 수정 | 수련방 목록과 자리 표시 |
| [room-live.spec.js](검증/room-live.spec.js.md) | 수정 | 두 계정 실시간 연동 |
| [settings.spec.js](검증/settings.spec.js.md) | 수정 | 약관 변경 후 재동의 |
| [timelapse.spec.js](검증/timelapse.spec.js.md) | 수정 | 타임랩스 저장과 공유 |
| [training.spec.js](검증/training.spec.js.md) | 수정 | 두 수련 모드와 복구 |
| [visual-compare.spec.js](검증/visual-compare.spec.js.md) | 수정 | 화면 비교용 캡처 |
| [wireframe.spec.js](검증/wireframe.spec.js.md) | 수정 | 실행 화면과 목차 생성 |
| [yard.spec.js](검증/yard.spec.js.md) | 수정 | 홈과 키보드 탐색 |
| [auth.spec.js](검증/auth.spec.js.md) | 수정 | 지연된 로그인 세션 조회 검사 |
| [화면 목차](검증/화면-목차.md) | 생성 | 76개 캡처를 탐색하는 뷰어 |

### 그림 파일

- [frontend/src/assets/icons/LICENSE](../../frontend/src/assets/icons/LICENSE)
- [frontend/src/assets/icons/alarm_clock.png](../../frontend/src/assets/icons/alarm_clock.png)
- [frontend/src/assets/icons/bar_chart.png](../../frontend/src/assets/icons/bar_chart.png)
- [frontend/src/assets/icons/books.png](../../frontend/src/assets/icons/books.png)
- [frontend/src/assets/icons/calendar.png](../../frontend/src/assets/icons/calendar.png)
- [frontend/src/assets/icons/cherry_blossom.png](../../frontend/src/assets/icons/cherry_blossom.png)
- [frontend/src/assets/icons/closed_book.png](../../frontend/src/assets/icons/closed_book.png)
- [frontend/src/assets/icons/cross_mark.png](../../frontend/src/assets/icons/cross_mark.png)
- [frontend/src/assets/icons/crossed_swords.png](../../frontend/src/assets/icons/crossed_swords.png)
- [frontend/src/assets/icons/gear.png](../../frontend/src/assets/icons/gear.png)
- [frontend/src/assets/icons/locked.png](../../frontend/src/assets/icons/locked.png)
- [frontend/src/assets/icons/open_book.png](../../frontend/src/assets/icons/open_book.png)
- [frontend/src/assets/icons/scroll.png](../../frontend/src/assets/icons/scroll.png)
- [frontend/src/assets/icons/trophy.png](../../frontend/src/assets/icons/trophy.png)
- [frontend/src/assets/icons/video_camera.png](../../frontend/src/assets/icons/video_camera.png)
- [frontend/src/assets/yard/spirit-fox.png](../../frontend/src/assets/yard/spirit-fox.png)
