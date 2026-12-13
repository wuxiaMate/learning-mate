# ClaimRequest.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dto/request/ClaimRequest.java) · [작업 기록](../README.md)

사용자가 확인한 목록의 기간과 버전 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.dto.request;

import java.time.LocalDate;

import com.wuxiamate.quest.enums.QuestPeriod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 수정 · 사용자가 확인한 목록의 기간과 버전 역할을 선언에 명시했다
/** 사용자가 확인한 목록의 기간과 버전 */
public record ClaimRequest(@NotNull QuestPeriod periodType, @NotNull LocalDate periodStart,
		@NotBlank @Size(max = 30) String catalogVersion) {}
```
