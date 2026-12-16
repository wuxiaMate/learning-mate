# 합동 수련방 초대·검색·실시간 공유

## 작업 목적과 흐름

현재 브랜치 `feat/kjh`에서 방을 찾고 복귀하는 동작과 같은 방에 연결된 계정 사이의 시간·영상·공지 공유를 개선했다. 두 계정의 브라우저 테스트와 MySQL 검증을 마친 뒤 [기능명세서](<../../docs/project plan/LearningMate_기능명세서_v1.2.xlsx>)에 결과를 기록했다.

1. 로컬과 원격의 `codex/together-rooms`가 모두 현재 브랜치와 같은 `53a51bf`를 가리키고 별도 작업 폴더에 미반영 소스가 없는지 확인했다. 요청에 따라 해당 작업 폴더와 두 브랜치를 삭제했다. 기존 구현은 현재 브랜치에 유지되며 새 브랜치는 만들지 않았다.
2. V19에서 방마다 초대 코드와 만료 시각을 추가했다. 초대는 방을 찾는 용도이며 실제 입장은 기존 비밀번호와 정원 검사, 영상 동의를 따른다.
3. 입관·상태 변경·출관 트랜잭션이 커밋되면 같은 방에 연결된 멤버에게 갱신을 알린다. 집중 구간은 서버 정산 계산기를 사용하고, 화면은 매초 증가시키면서 15초마다 서버 값으로 보정한다.
4. 영상의 송출과 수신을 분리했다. 같은 방의 카메라 송출자만 영상 제공을 시작할 수 있다. 영물 자리에서도 상대 영상을 볼 수 있고 내 카메라를 꺼도 수신은 계속된다.
5. 방 상단과 공지 목록은 최신 글을 먼저 표시한다. 첫 공지 고정과 고정 글 모아보기를 유지했다.

## 기능별 직접 확인 방법

[정문](http://localhost:5173/login)에서 일반 창에 테스트 계정 A, 시크릿 창에 테스트 계정 B로 로그인한다. 동시 수련 시에는 서로 가려지지 않는 창 또는 별도 기기를 사용한다. 같은 창에서 탭을 전환하면 기존 수련 화면의 숨김 처리가 일시정지를 요청할 수 있다.

| 기능 ID | 조작 | 통과 기준 |
|---|---|---|
| FC-RM-100-002 | B가 문파 입력칸에 코드나 전체 링크를 붙여 넣는다. 로그아웃한 창에서도 링크를 연다. | 로그인 후 입장 준비가 열리고 비밀번호 방은 신규 멤버에게 비밀번호를 요구한다. |
| FC-RM-100-014 | 코딩 카테고리를 선택한 다음 검색어를 지운다. | 코딩 방 전체와 결과 수가 표시된다. |
| FC-RM-100-021 | A가 코딩 방을 만들고 B가 이름 일부와 소개 일부를 각각 검색한다. | 일치한 방만 남고 어학 카테고리로 바꾸면 해당 방이 사라진다. |
| FC-RM-100-023 | 방 안에서 ×를 누르고 문파를 다시 연다. 새로고침 후에도 문파를 누른다. | 기존 접속이 유효하면 같은 방이 열린다. 새로고침 후에는 카메라 송출을 다시 동의해야 한다. |
| FC-RM-120-003 | B가 카메라를 선택하고 동의를 해제했다가 체크한다. | 동의 전에는 입장할 수 없다. 영물로 입장한 A에게 카메라 송출 권한을 요구하지 않는다. |
| FC-RM-130-004 | 아래의 자리 정렬 검증을 실행한다. | 수련 중, 자리 비움, 오늘 아직, 연결 끊김, 오프라인 순이고 같은 상태는 오늘 순공이 긴 순이다. |
| FC-RM-130-008 | ×, 문파로 나가기, 방 그만두기를 구분해 실행한다. | ×는 접속 유지, 나가기는 접속만 종료, 그만두기는 멤버십 종료다. 수련을 멈춰도 자동으로 멤버 자리가 빠지지 않는다. |
| FC-RM-130-010 | B만 송출하고 A에서 영상 재생을 본다. A도 카메라를 켠 뒤 B에서 영상 끄기를 누른다. | A 화면에 B 영상이 나타난다. B가 끄면 A 화면에서 B 영상만 사라지고 B는 A를 계속 볼 수 있다. |
| FC-RM-130-022 | A는 방을 열어 두고 B가 폐관 수련 시작, 일시정지, 재개, 출관을 차례로 한다. | B의 오늘 순공이 A 화면에서도 증가·정지·재개된다. 출관 후에는 집중 구간이 중복 없이 남는다. |
| FC-RM-140-005 | 방장이 멤버 초대에서 코드를 발급하고 복사한 다음 재발급한다. | 이전 코드는 즉시 무효다. 24시간 만료는 서버 테스트 시계를 사용한다. |
| FC-RM-150-017 | 최초 고정 글이 있는 방에서 일반 공지를 추가하고 양쪽 화면을 본다. | 최신 글이 공지 바와 목록 첫 번째에 노출되며 기존 고정 글도 별도로 볼 수 있다. |
| FC-RM-150-018 | 방장이 최신 공지를 삭제한다. | 숨긴 글은 목록과 상단에서 사라지고 이전 공지 또는 방 소개가 보인다. |

### 자리 정렬 검증

오늘 아직 수련하지 않은 계정은 영물과 작은 책상 아이콘, 수련 중인 계정은 강조 표시, 일시정지한 계정은 시계로 구분한다. 실제 공유 영상이 있으면 영상을 우선 표시한다. 세 상태를 동시에 보려면 같은 방에 세 계정이 필요하다. 두 테스트 계정만으로는 아래 고정 데이터 테스트에서 세 상태와 동률 기준을 한 번에 확인할 수 있다.

```powershell
Set-Location frontend
npx playwright test e2e/rooms.spec.js -g "수련 상태를 먼저"
```

수련 중 10분, 수련 중 2분, 자리 비움 60분, 자리 비움 30분, 오늘 아직 0분, 빈자리 순으로 표시되는지 확인한다. 실제 두 계정 테스트는 전용 MySQL과 로컬 Spring을 연결한 Vite 주소를 `E2E_BASE_URL`에 지정하고 `ROOM_LIVE_TEST=1`로 `npx playwright test e2e/room-live.spec.js`를 실행한다. 이 테스트는 전용 DB에 테스트 방과 수련 기록을 생성하고 종료한다.

## 검증 결과

| 범위 | 확인 결과 |
|---|---|
| MySQL 8.4 및 Maven verify | 152개 통과. 초대 재발급·만료·권한, 자정과 진행 중 시간, 세션·영상 신호 포함 |
| 프론트엔드 | Vitest 105개, Vite 빌드, 변경 파일 ESLint와 Oxlint 통과 |
| 기본 Playwright | 78개 통과. 실제 로그인, 시안 비교, 전용 서버 등 환경 설정이 필요한 126개 제외 |
| 별도 실제 API 연동 | 127.0.0.1의 테스트 DB 13318, Spring 18081, Vite 15174에서 독립 Chrome 세션 2개와 가상 카메라 사용. 초대 로그인, 검색, 영상 디코딩, 양방향 송출과 한쪽 중지, 시간 증감·정지, 공지와 재입장 확인 |
| 현재 개발 환경 | localhost 5173에서 새 프론트 모듈, 실제 계정의 검색 200, 무효 초대 404 확인. 개발 DB는 V19 적용 |
| 엑셀 | 19개 시트의 원본과 결과를 비교하고 Excel로 재계산했다. 합동 수련방 24개 ID 중 완료 20개, 완료 후 추가 확인 3개, 삭제 유지 1개다. P열 선택지와 조건부 서식, 필터, 요구사항·화면·작업구분 집계 범위를 갱신했다. 전체 수식 오류 0개 |

연두색은 실기기·다른 네트워크의 영상 연결(FC-RM-130-010), 실제 예약 시각의 방장 위임(FC-RM-900-020), 운영 전 탈퇴 계정 흐름(FC-SE-110-012)이다. 30인 동시 송출과 TURN 중계는 검증하지 않았다. 2분 끊김만으로 방장을 바꾸는 FC-RM-130-007은 계속 삭제 상태다.

현재 작업 폴더에서 이름을 바꾸거나 삭제한 소스 파일은 없다. 기존 엑셀은 같은 경로에 반영했고 수정 전 사본은 `.git/local-backups/2026-12-13-합동-수련방-확장/기능명세서-수정전.xlsx`에 보관했다. 정리한 별도 작업 폴더는 `C:/Users/Unpack/.codex/worktrees/learning-mate-together/learning-mate`다.

## 수련 전 내 자리 표시 수정

- 현상과 원인 — 오늘 순공 0초인 접속자의 상태가 `IDLE`일 때 선택한 영물을 빈자리용 책상으로 덮어쓰고 있었다.
- 수정 — 접속자는 영물 또는 실제 카메라 영상으로 표시한다. 영물 왼쪽 위의 작은 책상 아이콘으로 수련 전임을 알린다. 사진 예시와 실제 영상을 구분하고 영상이 끊기면 영물로 돌아간다.
- 확인 — 수정 전 본인 영물 표시 테스트 실패를 재현했다. 수정 후 방 화면 테스트 11개, 별도 실제 서버 두 계정 테스트 1개, Vite 빌드와 ESLint가 통과했다. 같은 상태를 재현한 화면에서 영물과 테두리가 온전히 보이는지 확인했다.
- [테스트 계정 A와 B의 자리 표시 재현 화면](수련-전-자리.png)


## 변경 파일별 코드 설명

- **초대**  [RoomInvitePanel.vue](초대/RoomInvitePanel.vue.md) · [RoomInviteService.java](초대/RoomInviteService.java.md) · [V19__room_invitation.sql](초대/V19__room_invitation.sql.md) · [YardView.vue](초대/YardView.vue.md) · [index.js](초대/index.js.md)
- **목록**  [RoomController.java](목록/RoomController.java.md) · [RoomDao.java](목록/RoomDao.java.md) · [RoomDao.xml](목록/RoomDao.xml.md) · [TogetherPanel.vue](목록/TogetherPanel.vue.md) · [rooms.js](목록/rooms.js.md) · [yard-features.css](목록/yard-features.css.md)
- **재입장**  [rooms.js](재입장/rooms.js.md) · [yard.js](재입장/yard.js.md)
- **순공**  [FocusSessionServiceImpl.java](순공/FocusSessionServiceImpl.java.md) · [FocusStateChanged.java](순공/FocusStateChanged.java.md) · [RoomSnapshot.java](순공/RoomSnapshot.java.md) · [RoomSnapshotService.java](순공/RoomSnapshotService.java.md) · [SessionEndService.java](순공/SessionEndService.java.md) · [SessionEventService.java](순공/SessionEventService.java.md) · [TogetherRoomPanel.vue](순공/TogetherRoomPanel.vue.md)
- **영상**  [RoomSeatAvatar.vue](영상/RoomSeatAvatar.vue.md) · [RoomSignalHandler.java](영상/RoomSignalHandler.java.md) · [roomMedia.js](영상/roomMedia.js.md)
- **공지**  [TogetherNoticePanel.vue](공지/TogetherNoticePanel.vue.md)
- **검증**  [RoomApiTest.java](검증/RoomApiTest.java.md) · [room-live.spec.js](검증/room-live.spec.js.md) · [rooms.spec.js](검증/rooms.spec.js.md)
