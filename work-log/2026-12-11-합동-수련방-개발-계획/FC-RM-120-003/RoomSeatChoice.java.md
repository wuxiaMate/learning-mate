# RoomSeatChoice.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSeatChoice.java)

방 입장에서 선택한 모습과 영상 공유 동의를 검증한다. 기본 영물은 동의 시각을 기록하지 않는다.

```java
import java.time.Instant;

public record RoomSeatChoice(Mode displayMode, PetLook petLook, boolean videoAgreed) {
	// ... 기본값과 enum 선언 생략
	public Instant consentedAt(Instant enteredAt) { // 추가
		if (displayMode == Mode.PET) {
			return null;
		}
		if (!videoAgreed) {
			throw new BusinessException(ErrorCode.ROOM_VIDEO_CONSENT_REQUIRED);
		}
		return enteredAt;
	}
}
```
