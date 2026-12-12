# EditTrainingRecordRequest.java

[EditTrainingRecordRequest.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/EditTrainingRecordRequest.java)

EditTrainingRecordRequest에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotBlank;

public record EditTrainingRecordRequest(
		@NotBlank @TextLength(max = 100) String title, UUID subjectId, UUID examId) {
}
```
