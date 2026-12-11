# RoomSeatChoiceTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomSeatChoiceTest.java)

기본 영물 무동의와 새 입장에서 카메라 영상 동의가 필요한 경우를 검증한다.

```java
class RoomSeatChoiceTest {
	@Test
	void petIsDefaultAndNeverRecordsCameraConsent() { // 추가
		var choice = new RoomSeatChoice(null, null, true);
		assertThat(choice.displayMode()).isEqualTo(Mode.PET);
		assertThat(choice.petLook()).isEqualTo(PetLook.WHITE);
		assertThat(choice.consentedAt(Instant.EPOCH)).isNull();
	}
	// ... 재입장 검증 생략
}
```
