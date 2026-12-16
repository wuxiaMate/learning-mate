# AccountPurgeServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/AccountPurgeServiceImpl.java) · [전체 변경 기록](../README.md)

계정 영구 삭제 전 방 회원·참여 기록을 정리한다. 이동한 관리 서비스의 import를 연결했다.

파일 위치는 그대로 유지했다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.user.service;

import com.wuxiamate.room.service.RoomAdministration;

/**
 * 계정 영구 삭제 (하드 삭제)
 * - 사용처: 탈퇴 계정 복구 화면의 '새로 시작', 탈퇴 30일 지난 계정
 * - 외래 키가 RESTRICT라 하위 테이블부터 지우고 users를 마지막에 지움
 * - 새 도메인 테이블(과목·수련·계획 등)이 생기면 purge에 삭제 순서대로 추가
 *   - 빠뜨리면 users 삭제 시 외래 키 위반으로 전체가 실패하고 롤백
 */
@Service
@RequiredArgsConstructor
public class AccountPurgeServiceImpl implements AccountPurgeService {
	// ... 기존 구현 생략
	private final RoomAdministration roomAdministration;
	// ... 기존 구현 생략
	private void deleteLocked(UUID userId) {
		// ... 기존 구현 생략
		roomAdministration.purgeAccountHistory(userId);
		// ... 기존 구현 생략
	}
	// ... 기존 구현 생략
}
```
