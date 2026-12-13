# RoomCreateRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomCreateRequest.java)

문자열 비밀번호, 시간 범위와 정원, 이름과 첫 공지 등 요청의 경계를 검증한다.

```java
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;

public record RoomCreateRequest(
		// ... 나머지 요청 선언 생략
		@Pattern(regexp = "[0-9]{4,8}") String password
		// ... 나머지 요청 선언 생략
) {
	@AssertTrue
	public boolean isWholeGoalHours() { // 추가
		return goalMinutes % 60 == 0;
	}
}
```
