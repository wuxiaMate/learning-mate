# ClaimRequest.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dto/request/ClaimRequest.java) · [작업 기록](../README.md)

클라이언트에 기간과 목록 버전만 요구한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 클라이언트에 기간과 목록 버전만 요구한다
package com.wuxiamate.quest.dto.request;

import java.time.LocalDate;

import com.wuxiamate.quest.enums.QuestPeriod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClaimRequest(@NotNull QuestPeriod periodType, @NotNull LocalDate periodStart,
		@NotBlank @Size(max = 30) String catalogVersion) {}
```
