# FocusSession.java

레코드 조회에 확정된 시간 합계와 이탈 횟수를 담아요. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/FocusSession.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.dto;
// … 기존 구현 생략

// 추가 또는 수정
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.dto.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.user.dto.User;

import lombok.AccessLevel;
// … 기존 구현 생략

// 추가 또는 수정
public class FocusSession extends BaseTimeEntity {
// … 기존 구현 생략

// 추가 또는 수정
	private Integer focusSeconds;
	private Integer awaySeconds;
	private Integer unknownSeconds;
	private Integer pausedSeconds;
	private Integer awayCount;
// … 기존 구현 생략
```
