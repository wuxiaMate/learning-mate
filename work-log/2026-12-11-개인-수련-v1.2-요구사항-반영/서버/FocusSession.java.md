# FocusSession.java

재시도에도 같은 이동 건수를 반환할 수 있도록 세션에 저장한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/FocusSession.java)

```java
package com.wuxiamate.focus.dto;
public class FocusSession extends BaseTimeEntity {

// ... 기존 구현 생략

// 추가 또는 수정
	private Integer awaySeconds;
	private Integer unknownSeconds;
	private Integer pausedSeconds;
	private Integer awayCount;
	private int pushedPlanCount;
	private String endReason;


	private Instant updatedAt;
```
