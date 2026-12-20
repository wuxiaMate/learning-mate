# HTTP 연동 테스트

실제 로컬 HTTP를 통해 일반 멤버·미가입과 탭 검사를 검증하며 방 ID·사용자 ID가 워커로 전송되지 않는지 확인한다.

[원본 파일](../../../backend/src/test/java/com/wuxiamate/sobaek/GuideClientTest.java)

```java
// 추가
			var reply = client.ask(userId, new GuideController.Prompt("방 공지 어디야", null, null, null, roomId));
			assertEquals(new GuideClient.Destination("together-room", null, false, roomId), reply.navigation());
			assertTrue(body.get().contains("\"room\":true"));
			assertTrue(body.get().contains("\"owner\":false"));
			assertFalse(body.get().contains(roomId.toString()));
			assertFalse(body.get().contains(userId.toString()));

			var wrongRoom = client.ask(userId, new GuideController.Prompt("방 공지 어디야", null, null, null, UUID.randomUUID()));
			assertNull(wrongRoom.navigation());
```
