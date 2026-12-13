# FocusStateChanged.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusStateChanged.java)

수련자 ID만 전달하는 이벤트다. 수련 제목과 기기 정보가 방 알림에 섞이지 않도록 했다.

## 주요 구현

```java
// 추가
package com.wuxiamate.focus.service;

import java.util.UUID;

/** 입관, 집중 상태 전환, 출관 후 다른 화면에서 순공을 다시 조회하기 위한 알림 */
public record FocusStateChanged(UUID userId) {
}
```
