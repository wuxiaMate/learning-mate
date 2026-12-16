# ClaimResult.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/quest/dto/response/ClaimResult.java) · [작업 기록](../README.md)

최초 지급 여부와 성장 결과를 전달한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 최초 지급 여부와 성장 결과를 전달한다
package com.wuxiamate.quest.dto.response;

import java.time.Instant;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.GrowthService.Summary;

public record ClaimResult(boolean granted, int reward, Instant claimedAt, Realm promotion, Summary growth) {}
```
