# RoomSettingsRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomSettingsRequest.java) · [전체 변경 기록](../README.md)

방 설정 변경 시 버전과 목표 시간, 비밀번호 변경 조건을 검사한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSettingsRequest.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.request;

import com.wuxiamate.room.enums.RoomCategory;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RoomSettingsRequest(
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 40) String name,
		@NotNull RoomCategory category,
		@Min(60) @Max(960) int goalMinutes,
		@Min(2) @Max(30) int capacity,
		@Size(max = 200) String description,
		@Size(max = 60) String nicknameRule,
		@NotNull PasswordAction passwordAction,
		@Pattern(regexp = "[0-9]{4,8}") String password) {
	@AssertTrue
	public boolean isWholeGoalHours() {
		return goalMinutes % 60 == 0;
	}

	@AssertTrue
	public boolean isPasswordActionValid() {
		return (passwordAction == PasswordAction.SET) == (password != null);
	}

	public enum PasswordAction {
		KEEP, SET, REMOVE
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 방장 설정 변경과 암호 처리 방식 */
public record RoomSettingsRequest(
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 40) String name,
		@NotNull RoomCategory category,
		@Min(60) @Max(960) int goalMinutes,
		@Min(2) @Max(30) int capacity,
		@Size(max = 200) String description,
		@Size(max = 60) String nicknameRule,
		@NotNull PasswordAction passwordAction,
		@Pattern(regexp = "[0-9]{4,8}") String password) {
	/** 1. 목표 분이 한 시간 단위인지 검사, 불일치 시 요청 검증 실패 */
	@AssertTrue
// … 기존 구현 생략
```
