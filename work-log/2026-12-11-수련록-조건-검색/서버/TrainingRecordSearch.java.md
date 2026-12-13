# TrainingRecordSearch.java

[TrainingRecordSearch.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/TrainingRecordSearch.java)

TrainingRecordSearch에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TrainingRecordSearch(
		@NotNull @Min(1000) @Max(9998) Integer year,
		@Min(1) @Max(12) Integer month,
		UUID subjectId,
		boolean withoutSubject,
		UUID examId,
		SessionKind kind,
		@TextLength(max = 100) String title,
		@Min(0) @Max(1000) Integer page,
		Order sort) {

	public boolean oldestFirst() {
		return sort == Order.OLDEST;
	}

	public enum Order {
		NEWEST, OLDEST
	}
}
```
