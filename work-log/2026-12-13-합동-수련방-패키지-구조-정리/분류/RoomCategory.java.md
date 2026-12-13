# RoomCategory.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/enums/RoomCategory.java) · [전체 변경 기록](../README.md)

방 목록 검색, 생성, 설정 변경에서 허용하는 카테고리를 정의한다. 저장된 코드 값은 유지했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomCategory.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.enums;

public enum RoomCategory {
	CERTIFICATE,
	LANGUAGE,
	CIVIL_SERVICE,
	NCS_JOB,
	CODING,
	SELF_GROWTH
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 수련방 목록의 분류 기준 */
public enum RoomCategory {
// … 기존 구현 생략
```
