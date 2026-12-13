# EditTrainingRecordRequest.java · FC-RC-120-005

[원본](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/EditTrainingRecordRequest.java) · [작업 기록](../README.md)

2,000자 제한과 공백 정규화를 적용한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

## 핵심 구현

```java
package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotBlank;

public record EditTrainingRecordRequest(
// 수정 · 2,000자 제한과 공백 정규화를 적용한다
		@NotBlank @TextLength(max = 100) String title, UUID subjectId, UUID examId,
		@TextLength(max = 2000) String note) {
	public EditTrainingRecordRequest {
		if (note != null) {
			note = note.replaceAll("(?U)^\\s+|\\s+$", "");
		}
	}
}
```
