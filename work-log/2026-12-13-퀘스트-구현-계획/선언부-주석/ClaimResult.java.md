# ClaimResult.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dto/response/ClaimResult.java) · [작업 기록](../README.md)

최초 지급 여부와 금액·시각·승급 및 최신 성장 결과 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.dto.response;

import java.time.Instant;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.GrowthService.Summary;

// 수정 · 최초 지급 여부와 금액·시각·승급 및 최신 성장 결과 역할을 선언에 명시했다
/** 최초 지급 여부와 금액·시각·승급 및 최신 성장 결과 */
public record ClaimResult(boolean granted, int reward, Instant claimedAt, Realm promotion, Summary growth) {}
```
