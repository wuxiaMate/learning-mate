# RankingApiTest.java · 선언부-주석

[원본](../../../backend/src/test/java/com/wuxiamate/ranking/RankingApiTest.java) · [작업 기록](../README.md)

RankingApiTest.java의 통합 테스트 의존성 가져오기 순서를 정리했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.ranking;
// … 기존 구현 생략
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
// 수정 · RankingApiTest.java의 통합 테스트 의존성 가져오기 순서를 정리했다
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
// … 기존 구현 생략
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.ranking.dao.RankingDao;
import com.wuxiamate.ranking.service.RankingSnapshotService;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.dto.User;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** MySQL 랭킹 집계·발행·순위 조회 통합 검증 */
class RankingApiTest extends FocusDataApiTestSupport {
	private static final Instant MONDAY = Instant.parse("2026-12-06T15:00:00Z");
	private static final Instant FIRST_RUN = MONDAY.plus(1, ChronoUnit.HOURS);
	private static final String API = "/api/rankings/hwasan?period=";
```
