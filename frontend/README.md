# LearningMate Frontend

Vue 3 + Vite + Vue Router + Pinia + Axios

디자인 기준은 **PC 수련장 최종본 v3**(화산문파 수련장)이에요. 시안의 HTML·CSS·JS를 Vue 컴포넌트와 Pinia 스토어로 옮겼고,
소셜 로그인은 실제 백엔드 인증 API(`docs/backend/01-auth.md`)와 이어져 있어요.

## 실행

```sh
npm install     # 처음 한 번, 또는 package.json 이 바뀌었을 때
npm run dev     # 개발 서버 → http://localhost:5173
npm run lint    # 코드 검사
npm run format  # 코드 정렬
npm run build   # 배포용 빌드 → dist/
```

`/api` 요청은 Vite 프록시가 `http://localhost:8080`(Spring)으로 넘겨요.

### 개발용 admin 입장 버튼

소셜 로그인 없이 연무장을 보려면 정문(`/login`)에 **admin 계정으로 입장** 버튼을 붙일 수 있어요.
local 프로필 백엔드의 테스트 로그인(`POST /api/dev/login`)을 그대로 쓰므로 백엔드 코드는 필요 없어요.

1. local Postgres에 admin 계정을 만들고 ID를 확인해요. (이미 있으면 그 ID만 보여 줘요)
   ```sh
   docker exec wuxiamate-postgres psql -U wuxiamate -d wuxiamate -c "insert into users (created_at, nickname, terms_agreed_at, timezone) select now(), 'admin', now(), 'Asia/Seoul' where not exists (select 1 from users where nickname = 'admin')" -c "select id from users where nickname = 'admin'"
   ```
2. `frontend/.env.development.local` 파일에 그 ID를 적어요. 이 파일은 PC마다 따로 두고 git에 올리지 않아요(`*.local`).
   ```sh
   VITE_DEV_ADMIN_USER_ID=15
   ```
3. 백엔드(local 프로필)를 켜고 `npm run dev`를 하면 정문 아래에 버튼이 생겨요.

버튼은 `npm run dev`에서만 보여요. 배포용 빌드(`npm run build`)에는 버튼 코드가 들어가지 않고,
백엔드도 local 프로필이 아니면 `/api/dev/login` 주소 자체가 없어요.

## 화면

| 화면 | 주소 | 파일 |
| --- | --- | --- |
| 화산 정문 (소셜 로그인) | `/login` | `src/views/LoginView.vue` |
| 소셜 로그인 콜백 · 무호 정하기 | `/auth/callback/:provider` | `src/views/OAuthCallbackView.vue` |
| 화산문파 수련장 (연무장) | `/` | `src/views/YardView.vue` |

연무장 안의 기능은 모두 정중앙 두루마리(`components/yard/ScrollPanel.vue`)에서 열려요.

| 두루마리 | 파일 |
| --- | --- |
| 폐관 수련 · 운기 조식 준비 (보상 안내 → 수련 환경·카메라 → 배치 안내) | `components/panels/PreparePanel.vue` |
| 수련 일정 (주간표 + 선택한 날, 계획 추가·수정·삭제, 겹침 안내) | `components/panels/SchedulePanel.vue`, `ScheduleEditor.vue` |
| 과목 관리 | `components/panels/TaxonomyPanel.vue`, `TaxonomyEditPanel.vue` |
| 수련록 · 기록 찾기 | `components/panels/RecordsPanel.vue`, `RecordSession.vue` |
| 수련 상세 (기록 수정, 구간, 이벤트, 타임랩스) | `components/panels/RecordDetailPanel.vue`, `RoundDetail.vue` |
| 순공 통계 (주간 막대, 월간 잔디, 기간 선택) | `components/panels/StatsPanel.vue` |
| 문파 (방 목록, 방 만들기, 초대, 영상 공유, 수련방) | `components/panels/Together*.vue` |
| 설정 (순공 기준, 자리 이탈, 화면, 내 계정·로그아웃) | `components/panels/SettingsPanel.vue` |
| 출관 확인, 진행 중인 수련 복구 | `components/panels/EndPanel.vue`, `RecoveryPanel.vue` |
| v0.4 화면 예시 (카메라 판정, 기록 저장, 수련방 연결) | `components/panels/ReferencePanel.vue`, `lib/references.js` |

## 데이터

백엔드에 계획·기록·통계 API가 생기기 전까지 시안과 같은 방식으로 브라우저(`localStorage`)에 저장해요.
로그인한 사용자 ID마다 따로 저장하고, 처음 들어오면 시안의 예시 계획·기록·시험으로 시작해요.

| 스토어 | 하는 일 |
| --- | --- |
| `stores/auth.js` | `/api/auth/me`로 받은 로그인 사용자, 로그아웃 |
| `stores/journal.js` | 계획, 수련 기록, 시험, 과목·태그, 설정, 수련 현황 계산 |
| `stores/training.js` | 진행 중인 폐관 수련·운기 조식 (타이머, 일시정지, 목표 달성, 복구, 내공 보상) |
| `stores/yard.js` | 두루마리 열기, 왼쪽 탐색, 현황판, 일정·통계·수련록 보기 상태 |
| `stores/rooms.js` | 문파 수련방, 초대 코드, 영상 공유 |

## 테스트

```sh
npm run test:unit   # Vitest: 스토어·날짜 계산·로그인 화면
npm run test:e2e    # Playwright: 설치된 Chrome과 가짜 카메라로 모든 흐름 확인 (/api는 테스트가 응답)
npm test            # 둘 다
```

필요할 때만 켜는 확인도 있어요.

```sh
# 실제 Spring 백엔드(local 프로필)와 DB를 띄운 뒤 인증 흐름 확인
BACKEND_E2E=1 npx playwright test backend-integration

# 시안 폴더와 화면을 같은 시각·같은 기록으로 찍어 test-results/compare/에 나란히 저장
PROTOTYPE_DIR=<PC-수련장-최종본-v3 폴더> npx playwright test visual-compare

# 배포용 빌드로 확인하려면 npm run build && npx vite preview --port 4173 후
E2E_BASE_URL=http://localhost:4173 npx playwright test
```

## 폴더

```
src/
├─ api/          백엔드 호출 (client.js = 공통 Axios, auth.js = 소셜 로그인)
├─ assets/       시안의 그림·영상·글꼴(여씨향약언해)과 스타일 (styles/ 는 시안 CSS 그대로)
├─ components/
│  ├─ gate/      화산 정문 배경과 로그인 기둥, 개발용 admin 입장 버튼
│  ├─ yard/      연무장: 상태판, 현황판, 왼쪽 탐색, 수련 조작, 하루 풍경, 두루마리
│  └─ panels/    두루마리 안의 화면들
├─ lib/          날짜 계산, 그림 주소, 수련 환경 기본값, 배경음, 화면 예시
├─ router/       주소 ↔ 화면 연결, 로그인 확인 가드
├─ stores/       Pinia 스토어
└─ views/        화면(페이지)
e2e/             Playwright 테스트
```
