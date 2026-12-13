# RoomCreateRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomCreateRequest.java) · [전체 변경 기록](../README.md)

방을 만들 때 이름, 카테고리, 목표, 정원, 비밀번호의 입력 범위를 검증한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomCreateRequest.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.request;

import java.util.UUID;

import com.wuxiamate.room.enums.RoomCategory;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RoomCreateRequest(
		@NotNull UUID requestKey,
		@NotBlank @Size(max = 40) String name,
		@NotNull RoomCategory category,
		@Min(60) @Max(960) int goalMinutes,
		@Min(2) @Max(30) Integer capacity,
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 200) String description,
		@Size(max = 300) String firstNotice,
		@Size(max = 60) String nicknameRule) {
	@AssertTrue
	public boolean isWholeGoalHours() {
		return goalMinutes % 60 == 0;
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 생성 요청 키와 방의 초기 설정 및 첫 공지 */
public record RoomCreateRequest(
		@NotNull UUID requestKey,
		@NotBlank @Size(max = 40) String name,
		@NotNull RoomCategory category,
		@Min(60) @Max(960) int goalMinutes,
		@Min(2) @Max(30) Integer capacity,
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 200) String description,
		@Size(max = 300) String firstNotice,
		@Size(max = 60) String nicknameRule) {
	/** 1. 목표 분이 한 시간 단위인지 검사, 불일치 시 요청 검증 실패 */
	@AssertTrue
// … 기존 구현 생략
```
