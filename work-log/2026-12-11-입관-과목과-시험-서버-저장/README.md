# 입관 과목과 시험 서버 저장

새 수련의 과목·시험이 수련록 상세와 검색에 나오도록 입관 요청과 DB 저장을 연결했다. 소유 과목과 선택 가능한 시험을 검증하고, 계획에 이미 연결된 시험은 유지한다. 동일 키 재시도는 원래 세션을 반환한다. 기존 클라이언트에 두 ID가 없어도 입관할 수 있다.

검증 항목은 새 수련의 과목·시험 저장과 활성 수련 조회, 기존 중복 입관 및 보상 흐름이다.

## 수정 코드

- [StartFocusSessionRequest.java](서버/StartFocusSessionRequest.java.md)
- [FocusSession.java](서버/FocusSession.java.md)
- [FocusSessionServiceImpl.java](서버/FocusSessionServiceImpl.java.md)
- [FocusSessionDao.xml](서버/FocusSessionDao.xml.md)
- [StartFocusSessionResponse.java](서버/StartFocusSessionResponse.java.md)
- [PreparePanel.vue](화면/PreparePanel.vue.md)
- [training.js](화면/training.js.md)
- [FocusSessionStartTest.java](서버/FocusSessionStartTest.java.md)
- [SessionRewardTest.java](서버/SessionRewardTest.java.md)
