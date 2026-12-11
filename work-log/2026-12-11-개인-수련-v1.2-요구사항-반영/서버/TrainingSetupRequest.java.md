# TrainingSetupRequest.java

서버가 읽어야 할 설정 필드와 값 범위를 정의한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/dto/request/TrainingSetupRequest.java)

```java
// 추가 또는 수정
package com.wuxiamate.user.dto.request;

import java.util.UUID;

import com.wuxiamate.focus.enums.SessionPlace;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record TrainingSetupRequest(
        @Min(1) @Max(180) Integer minutes,
        UUID subjectId,
        @NotNull SessionPlace place,
        @NotNull @Pattern(regexp = "NONE|RAIN|WIND") String track,
        @NotNull @Min(0) @Max(100) Integer volume,
        @NotNull @Pattern(regexp = "CYCLE|CLOCK|TARGET") String skyTime,
        @NotNull Boolean incense,
        @NotNull @Min(0) Integer version) {
}
```
