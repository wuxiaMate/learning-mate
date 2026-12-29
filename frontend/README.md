# LearningMate Frontend

Vue 3 + Vite + Vue Router + Pinia + Axios

휴대폰에서는 화면을 채우고 넓은 창에서는 최대 450px의 세로 화면을 중앙에 표시합니다. 390 × 844를 디자인 기준으로 사용하며 실제 높이는 브라우저와 안전 영역에 맞춥니다. 앱 패키징과 배포는 별도입니다.

홈 하단에는 기록(수련록·통계), 학습 도우미, 학습 자료, 수련, 퀘스트, 랭킹, 영웅담이 있습니다. 상단 초상은 성장, 톱니바퀴는 설정, 건물 간판은 합동 수련방으로 연결됩니다. 영물을 누르면 질문과 바로가기를 사용할 수 있습니다. [아이콘](src/assets/icons)은 [Microsoft Fluent Emoji](https://github.com/microsoft/fluentui-emoji)의 PNG를 사용합니다. [라이선스](src/assets/icons/LICENSE)를 함께 보관합니다.

## 실행

```sh
npm install     # 처음 한 번, 또는 package.json 이 바뀌었을 때
npm run dev     # 개발 서버 → http://localhost:5173
npm run lint    # 코드 검사
npm run format  # 코드 정렬
npm run build   # 배포용 빌드 → dist/
```

`/api` 요청은 Vite 프록시가 `http://localhost:8080`(Spring)으로 넘겨요. 서버 주소는 실행 환경 변수 `LEARNINGMATE_BACKEND`로 바꿀 수 있습니다. 개발 도구가 하단 수련 버튼을 덮지 않도록 `VITE_DEVTOOLS=true`를 지정한 경우에만 Vue 개발 도구를 켭니다.

### 개발용 계정 입장 버튼

`npm run dev`로 정문(`/login`)을 열면 **테스트 계정 A로 입장**, **테스트 계정 B로 입장**, **테스트 계정 C로 입장** 버튼이 보여요.
local 프로필로 백엔드를 실행하면 `LocalDataSeeder`가 세 테스트 계정과 `admin` 계정을 준비해요.
각 버튼은 선택한 무호로 `POST /api/dev/login`을 호출해서 연무장으로 들어가요.

**admin 계정으로 입장** 버튼도 표시하려면 Git에서 제외되는 `frontend/.env.development.local`에 다음 값을 추가하고 개발 서버를 다시 켜요.

```sh
VITE_DEV_ADMIN_NICKNAME=admin
```

버튼은 `npm run dev`와 팀 전용 배포에서만 보여요. 팀 전용 배포는 사이트 전체를 팀 비밀번호로 막은 상태이고, 테스트 계정 A·B·C로만 입장할 수 있어요. ([tools/prod-server](../tools/prod-server/README.md))
공개 배포용 빌드(`npm run build`)에는 버튼 코드가 들어가지 않고, 백엔드도 local이나 test-login 프로필이 아니면 `/api/dev/login` 주소 자체가 없어요.

## 화면

| 화면 | 주소 | 파일 |
| --- | --- | --- |
| 화산 정문 (소셜 로그인) | `/login` | `src/views/LoginView.vue` |
| 소셜 로그인 콜백 | `/auth/callback/:provider` | `src/views/OAuthCallbackView.vue` |
| 약관 동의 · 무호 · 직업 · 문파 | `/signup/terms` · `/signup/profile` · `/signup/occupation` · `/signup/sect` | `src/views/Signup*View.vue` |
| 기존 회원 직업 입력 | `/account/occupation` | `src/views/SignupOccupationView.vue` |
| 계정 복구 | `/account/recovery` | `src/views/AccountRecoveryView.vue` |
| 약관 · 개인정보 | `/policies/terms` · `/policies/privacy` | `src/views/PolicyView.vue` |
| 화산문파 수련장 (연무장) | `/` | `src/views/YardView.vue` |

연무장과 수련 상태를 유지하면서 ScrollPanel 안에서 기능 화면을 바꿉니다. 수련 선택은 하단에, 종료와 복구는 확인창으로 표시합니다. 브라우저 뒤로가기는 열린 편집창부터 닫습니다.

| 화면 | 파일 |
| --- | --- |
| 수련 선택 | `components/yard/TrainingChoice.vue` |
| 현황 · 오늘 일정 · 시험 | `components/yard/PlanBoard.vue` |
| 학습 도우미 · 시험 일정 | `components/panels/StudyAgentPanel.vue`, `ExamList.vue` |
| 성장 · 퀘스트 · 랭킹 · 영웅담 | `components/panels/{Growth,Quest,Ranking,HeroStory,StoryEpisode}Panel.vue` |
| 폐관 수련 · 운기 조식 준비 (보상 안내 → 수련 환경·카메라 → 배치 안내) | `components/panels/PreparePanel.vue` |
| 과목 관리 | `components/panels/TaxonomyPanel.vue`, `TaxonomyEditPanel.vue` |
| 수련록 (월간 달력, 날짜별 일정과 수련 기록, 일정 추가·수정·삭제) | `components/panels/RecordsPanel.vue`, `EventEditor.vue`, `RecordSession.vue`, `lib/events.js` |
| 일정 10분 전 푸시 알림 (첫 안내, 설정, 서비스 워커) | `components/yard/AlarmPrompt.vue`, `components/panels/AlarmSetting.vue`, `lib/push.js`, `public/sw.js` |
| 수련 상세 (기록 수정, 구간, 이벤트, 타임랩스) | `components/panels/RecordDetailPanel.vue`, `RoundDetail.vue` |
| 순공 통계 (주간 막대, 월간 잔디, 기간 선택) | `components/panels/StatsPanel.vue` |
| 문파 (방 목록, 방 만들기, 초대, 참여한 방, 수련방) | `components/panels/Together*.vue` |
| 설정 (순공 기준, 자리 이탈, 화면, 내 계정·로그아웃) | `components/panels/SettingsPanel.vue` |
| 출관 확인, 진행 중인 수련 복구 | `components/panels/EndPanel.vue`, `RecoveryPanel.vue` |
| v0.4 화면 예시 (카메라 판정, 기록 저장, 수련방 연결) | `components/panels/ReferencePanel.vue`, `lib/references.js` |

## 데이터

일정, 기록, 통계는 서버의 API를 조회합니다. 사용자별 로컬 상태와 IndexedDB 타임랩스는 브라우저에 유지합니다. 푸시 알림은 저장소 루트의 `.env`에 `VAPID_PUBLIC_KEY`와 `VAPID_PRIVATE_KEY`가 있어야 켤 수 있고, 아이폰은 홈 화면에 추가한 앱에서만 받을 수 있습니다.

| 스토어 | 하는 일 |
| --- | --- |
| `stores/auth.js` | `/api/auth/me`로 받은 로그인 사용자, 로그아웃 |
| `stores/journal.js` | 수련 기록, 시험, 과목·태그, 설정, 수련 현황 계산 |
| `stores/training.js` | 진행 중인 폐관 수련·운기 조식 (타이머, 일시정지, 목표 달성, 복구, 내공 보상) |
| `stores/yard.js` | 패널 열기와 이전 화면 복귀, 현황판, 통계·수련록 보기 상태 |
| `stores/rooms.js` | 문파 수련방, 초대 코드, 입장한 방 |
| `stores/roomConnections.js` | 입장한 방마다 유지하는 실시간 연결과 재접속 |

## 폴더

```
src/
├─ api/          백엔드 호출 (client.js = 공통 Axios, auth.js = 소셜 로그인)
├─ assets/       시안의 그림·영상·글꼴(여씨향약언해)과 스타일 (styles/mobile.css에 앱 배치 규칙)
├─ components/
│  ├─ gate/      화산 정문 배경과 로그인 기둥, 개발용 admin 입장 버튼
│  ├─ yard/      연무장: 상태판, 현황판, 하단 메뉴, 수련 조작, 하루 풍경, 공통 패널
│  └─ panels/    기능별 화면
├─ lib/          날짜 계산, 그림 주소, 수련 환경 기본값, 배경음, 화면 예시
├─ router/       주소 ↔ 화면 연결, 로그인 확인 가드
├─ stores/       Pinia 스토어
└─ views/        화면(페이지)
```
