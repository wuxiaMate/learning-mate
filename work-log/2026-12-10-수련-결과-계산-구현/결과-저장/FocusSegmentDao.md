# FocusSegmentDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dao/FocusSegmentDao.java)

계산 구간을 세션별로 삭제하고 정해진 순번과 UUID로 일괄 삽입한다.

```java
// 수정 또는 추가
package com.wuxiamate.focus.dao;

import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.calculator.SessionTimeCalculator.Segment;

@Mapper
public interface FocusSegmentDao {
	record Row(UUID id, int seq, Segment segment) {
	}

	void deleteBySessionId(@Param("sessionId") UUID sessionId);

	void insertAll(@Param("sessionId") UUID sessionId, @Param("rows") List<Row> rows);
}
```
