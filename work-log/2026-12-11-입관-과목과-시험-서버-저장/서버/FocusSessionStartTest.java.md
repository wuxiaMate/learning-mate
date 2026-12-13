# FocusSessionStartTest.java

[FocusSessionStartTest.java](../../../backend/src/test/java/com/wuxiamate/focus/FocusSessionStartTest.java)

FocusSessionStartTest에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```java
			accountPurgeService.purge(userId);
		}
	}

	@Test
	void 입관한_과목과_시험을_서버_기록에_저장한다() {
		UUID subject = UUID.randomUUID();
		UUID exam = UUID.randomUUID();
		jdbc.update("INSERT INTO subjects (id, user_id, name) VALUES (?, ?, '과목')",
				subject.toString(), userId.toString());
		jdbc.update("INSERT INTO exams (id, user_id, name, exam_date) VALUES (?, ?, '시험', '2099-01-01')",
				exam.toString(), userId.toString());
		var request = new StartFocusSessionRequest(UUID.randomUUID(), UUID.randomUUID(), SessionKind.SECLUSION,
				"시험 준비", 120, SessionPlace.CAVE, OffsetDateTime.now(), "PC_WEB", "test-build", null, subject, exam);
		var result = focusSessionService.start(userId, request).session();
		var active = focusSessionService.active(userId, request.clientDeviceId()).orElseThrow().session();
		assertThat(active.getId()).isEqualTo(result.getId());
		assertThat(active.getSubjectId()).isEqualTo(subject);
		assertThat(active.getExamId()).isEqualTo(exam);
	}

	@Test
	void 요청을_재시도하면_같은_세션과_시작_시각을_돌려준다() {
		var request = request(UUID.randomUUID(), UUID.randomUUID());
		var created = focusSessionService.start(userId, request);
```

```java
	private StartFocusSessionRequest request(UUID clientKey, UUID deviceId) {
		var startedAt = OffsetDateTime.ofInstant(Instant.now().minusSeconds(10), ZoneOffset.ofHours(9))
				.withNano(123_456_789);
		return new StartFocusSessionRequest(clientKey, deviceId, SessionKind.SECLUSION,
				"집중 수련", 120, SessionPlace.CAVE, startedAt, "PC_WEB", "test-build", null, null, null);
	}
}
```
