# FocusDataApiTestSupport.java

[FocusDataApiTestSupport.java](../../../backend/src/test/java/com/wuxiamate/support/FocusDataApiTestSupport.java)

FocusDataApiTestSupport에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```java
		return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
	}

	/** 1. 테스트 서버의 실제 할당 포트에 요청 경로를 붙여 주소 구성 */
	protected URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}

	/** 테스트 중 교체할 수 있는 시계를 우선 빈으로 등록 */
```
