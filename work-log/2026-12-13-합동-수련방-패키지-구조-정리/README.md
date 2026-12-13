# 합동 수련방 패키지 구조 정리

2026-12-13 · feat/kjh · 기준 d8c9a53 · [퀘스트 개발 계획](../2026-12-13-퀘스트-구현-계획/README.md)

## 목적과 결과

focus·ranking·plan의 패키지 구성에 맞춰 room 최상위 Java 파일 23개를 이동했다. 컨트롤러와 서비스 안의 요청·응답·이벤트 10개를 별도 파일로 분리했다. 서비스에 있던 활동 커서, 공지 조회 행, 답변 작성자 타입은 RoomDao 안으로 옮겼다. 방 API의 경로, 요청·응답 필드, SQL, 스케줄, 영상 동의와 탈퇴 처리 규칙을 유지했다.

- controller에서 HTTP 요청을 받고 service에서 업무를 처리하며 dao에서 DB를 조회한다. dto/request, dto/response, 공용 dto, enums로 입력·출력·공통 값·분류를 나눴다.
- scheduler는 미접속 방장 위임과 활동 정리를 맡는다. websocket에 소켓 설정·신호·접속 관리를 모았다. event는 탈퇴 완료 후 알림에 쓰는 데이터를 담는다.
- XML 매퍼와 계정 서비스 2개, 테스트 2개의 참조를 갱신했다. 새 패키지 경계를 넘는 메서드만 필요한 범위에서 공개했다. 파일 자체를 폐기한 경우는 없다.

## 검증 결과

1. 별도 MySQL 테스트 DB(13317)에서 backend의 Maven clean test 156개 통과. RoomApiTest 21개와 RoomSeatChoiceTest 2개 포함. 이동 전 클래스가 남지 않은 상태에서 검사했다.
2. Playwright rooms.spec.js의 모의 API 시나리오 11개가 통과했다. 서버의 실제 영상 통화는 이번에 수동 검증하지 않았다.
3. 퀘스트 목록 변경 뒤 전체 Maven 테스트 156개를 다시 통과했다. 기존 RoomSignalHandler의 deprecated API 컴파일 경고는 남아 있다.

## 파일별 변경과 경로

아래 Java 경로는 별도 표기가 없으면 backend/src/main/java/com/wuxiamate/room 기준이다. 각 파일 설명에서 새 원본과 변경 코드를 확인할 수 있다.

| 코드 문서 | 이전 위치 | 현재 위치 | 역할 |
| --- | --- | --- | --- |
| [RoomController.java](요청-처리/RoomController.java.md) | RoomController.java | controller/RoomController.java | 수련방 HTTP 요청을 서비스에 전달하고 응답을 반환한다. |
| [RoomDao.java](데이터-접근/RoomDao.java.md) | RoomDao.java | dao/RoomDao.java | MyBatis의 수련방 조회·저장 인터페이스다. |
| [RoomSeatChoice.java](공통-값/RoomSeatChoice.java.md) | RoomSeatChoice.java | dto/RoomSeatChoice.java | 카메라·영물 선택과 영상 공유 동의를 검증한다. |
| [RoomCreateRequest.java](요청-데이터/RoomCreateRequest.java.md) | RoomCreateRequest.java | dto/request/RoomCreateRequest.java | 방을 만들 때 이름, 카테고리, 목표, 정원, 비밀번호의 입력 범위를 검증한다. |
| [RoomHostTransferRequest.java](요청-데이터/RoomHostTransferRequest.java.md) | RoomAdministration.java 내부 HostTransferRequest | dto/request/RoomHostTransferRequest.java | 새 방장의 멤버 ID와 요청 버전을 검증한다. |
| [RoomJoinRequest.java](요청-데이터/RoomJoinRequest.java.md) | RoomJoinRequest.java | dto/request/RoomJoinRequest.java | 입장에 필요한 비밀번호, 닉네임과 자리 설정을 받는다. |
| [RoomNoticePinRequest.java](요청-데이터/RoomNoticePinRequest.java.md) | RoomNoticeService.java 내부 PinRequest | dto/request/RoomNoticePinRequest.java | 공지 고정 여부와 변경 대상 버전을 받는다. |
| [RoomNoticeRequest.java](요청-데이터/RoomNoticeRequest.java.md) | RoomNoticeService.java 내부 NoticeRequest | dto/request/RoomNoticeRequest.java | 공지의 공백과 300자 길이 제한을 검증한다. |
| [RoomReplyRequest.java](요청-데이터/RoomReplyRequest.java.md) | RoomNoticeService.java 내부 ReplyRequest | dto/request/RoomReplyRequest.java | 답변의 공백과 200자 길이 제한을 검증한다. |
| [RoomSeatUpdateRequest.java](요청-데이터/RoomSeatUpdateRequest.java.md) | RoomSeatUpdateRequest.java | dto/request/RoomSeatUpdateRequest.java | 입장 이후 자리 표시 방식과 동의를 변경한다. |
| [RoomSettingsRequest.java](요청-데이터/RoomSettingsRequest.java.md) | RoomSettingsRequest.java | dto/request/RoomSettingsRequest.java | 방 설정 변경 시 버전과 목표 시간, 비밀번호 변경 조건을 검사한다. |
| [RoomActivityPage.java](응답-데이터/RoomActivityPage.java.md) | RoomActivityService.java 내부 Page | dto/response/RoomActivityPage.java | 방 활동과 다음 페이지 조회 기준을 반환한다. |
| [RoomDirectory.java](응답-데이터/RoomDirectory.java.md) | RoomController.java 내부 Directory | dto/response/RoomDirectory.java | 공개 방 목록, 개수, 현재 참여 중인 방 ID를 반환한다. |
| [RoomEntry.java](응답-데이터/RoomEntry.java.md) | RoomEntry.java | dto/response/RoomEntry.java | 입장 준비 정보와 멤버, 참여 결과를 묶는다. |
| [RoomHostTransferResult.java](응답-데이터/RoomHostTransferResult.java.md) | RoomAdministration.java 내부 HostTransferResult | dto/response/RoomHostTransferResult.java | 방장 이양이 끝난 후 멤버 ID와 갱신 버전을 반환한다. |
| [RoomInvite.java](응답-데이터/RoomInvite.java.md) | RoomInviteService.java 내부 Invite | dto/response/RoomInvite.java | 초대 코드와 만료 시각을 담는다. |
| [RoomNoticeBoard.java](응답-데이터/RoomNoticeBoard.java.md) | RoomNoticeService.java 내부 Board | dto/response/RoomNoticeBoard.java | 방 안내와 공지·답변을 하나의 응답으로 반환한다. |
| [RoomSnapshot.java](응답-데이터/RoomSnapshot.java.md) | RoomSnapshot.java | dto/response/RoomSnapshot.java | 방 내 실시간 자리 상태와 목표 달성 인원을 표현한다. |
| [RoomSummary.java](응답-데이터/RoomSummary.java.md) | RoomSummary.java | dto/response/RoomSummary.java | 입장 전에 공개하는 방 요약 정보를 모은다. |
| [RoomCategory.java](분류/RoomCategory.java.md) | RoomCategory.java | enums/RoomCategory.java | 방 목록 검색, 생성, 설정 변경에서 허용하는 카테고리를 정의한다. |
| [MembershipsWithdrawn.java](탈퇴-이벤트/MembershipsWithdrawn.java.md) | RoomAdministration.java 내부 MembershipsWithdrawn | event/MembershipsWithdrawn.java | 탈퇴 트랜잭션에서 대상 사용자와 방 목록을 전달한다. |
| [RoomActivityCleanupJob.java](예약-작업/RoomActivityCleanupJob.java.md) | RoomActivityCleanupJob.java | scheduler/RoomActivityCleanupJob.java | 예약 시각에 보존 기간이 지난 방 활동을 정리한다. |
| [RoomInactiveHostJob.java](예약-작업/RoomInactiveHostJob.java.md) | RoomInactiveHostJob.java | scheduler/RoomInactiveHostJob.java | 장기 미접속 방장의 위임 후보를 조회하고 위임이 성공하면 참여자에게 알린다. |
| [RoomActivityService.java](수련방-서비스/RoomActivityService.java.md) | RoomActivityService.java | service/RoomActivityService.java | 멤버의 활동 조회 권한과 페이지 크기를 검사한다. |
| [RoomAdministration.java](수련방-서비스/RoomAdministration.java.md) | RoomAdministration.java | service/RoomAdministration.java | 방장 이양, 설정, 퇴장, 탈퇴 시 멤버십 정리를 담당한다. |
| [RoomAdmission.java](수련방-서비스/RoomAdmission.java.md) | RoomAdmission.java | service/RoomAdmission.java | 입장 준비, 비밀번호·정원 확인, 참여 기록 저장과 자리 갱신을 담당한다. |
| [RoomInviteService.java](수련방-서비스/RoomInviteService.java.md) | RoomInviteService.java | service/RoomInviteService.java | 방장 권한 확인 후 초대 코드를 발급하고 유효한 코드로 방을 조회한다. |
| [RoomNoticeService.java](수련방-서비스/RoomNoticeService.java.md) | RoomNoticeService.java | service/RoomNoticeService.java | 공지·답변을 조회하고 작성·고정·삭제 권한과 버전을 확인한다. |
| [RoomService.java](수련방-서비스/RoomService.java.md) | RoomService.java | service/RoomService.java | 방 생성 요청의 중복을 확인하고 방, 방장 멤버, 첫 공지를 저장한다. |
| [RoomSnapshotService.java](수련방-서비스/RoomSnapshotService.java.md) | RoomSnapshotService.java | service/RoomSnapshotService.java | 자리별 순공과 참여 상태를 합산해 화면 정보를 만든다. |
| [RoomPresence.java](실시간-연결/RoomPresence.java.md) | RoomPresence.java | websocket/RoomPresence.java | 참여별 연결과 재접속 유예를 관리한다. |
| [RoomSignalHandler.java](실시간-연결/RoomSignalHandler.java.md) | RoomSignalHandler.java | websocket/RoomSignalHandler.java | 접속을 검사하고 영상 신호와 방 상태를 전달한다. |
| [RoomSocketConfig.java](실시간-연결/RoomSocketConfig.java.md) | RoomSocketConfig.java | websocket/RoomSocketConfig.java | 수련방 웹소켓 경로와 로그인·참여 검증을 등록한다. |
| [RoomApiTest.java](회귀-검증/RoomApiTest.java.md) | 경로 유지 | backend/src/test/java/com/wuxiamate/room/RoomApiTest.java | 수련방 HTTP, 영상 신호, 예약 작업, 탈퇴 회귀 테스트다. |
| [RoomSeatChoiceTest.java](회귀-검증/RoomSeatChoiceTest.java.md) | 경로 유지 | backend/src/test/java/com/wuxiamate/room/RoomSeatChoiceTest.java | 영물 기본값과 카메라 동의 검증을 담당한다. |
| [AccountPurgeServiceImpl.java](계정-연동/AccountPurgeServiceImpl.java.md) | 경로 유지 | backend/src/main/java/com/wuxiamate/user/service/AccountPurgeServiceImpl.java | 계정 영구 삭제 전 방 회원·참여 기록을 정리한다. |
| [UserServiceImpl.java](계정-연동/UserServiceImpl.java.md) | 경로 유지 | backend/src/main/java/com/wuxiamate/user/service/UserServiceImpl.java | 탈퇴 신청 시 방 멤버십 종료를 호출한다. |
| [RoomDao.xml](데이터-접근/RoomDao.xml.md) | 경로 유지 | backend/src/main/resources/mapper/RoomDao.xml | 매퍼 이름과 결과 타입을 옮긴 자바 클래스에 맞췄다. |

## 선언부 주석 보완

기존 파일별 설명에 선언 예시를 덧붙였다. 운영 33개와 테스트 2개에서 역할, 처리 순서, 분기와 오류 코드를 선언 앞에 배치했다. 본문에 있던 재시작 유예, 탈퇴 잠금 경합, 전송 오류 설명도 메서드 앞으로 옮겼다. 기존 버전과 주석 및 공백을 제외하고 비교한 결과 35개 모두 실행 코드가 같았다. RoomApiTest와 RoomSeatChoiceTest 23건이 통과했다.
