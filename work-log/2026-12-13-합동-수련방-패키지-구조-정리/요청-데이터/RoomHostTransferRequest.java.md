# RoomHostTransferRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomHostTransferRequest.java) · [전체 변경 기록](../README.md)

새 방장의 멤버 ID와 요청 버전을 검증한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomAdministration.java 내부 HostTransferRequest`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RoomHostTransferRequest(@NotNull UUID memberId, @NotNull @Min(0) Integer version) {
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 방장 위임 대상과 요청 시점의 버전 */
public record RoomHostTransferRequest(@NotNull UUID memberId, @NotNull @Min(0) Integer version) {
// … 기존 구현 생략
```
