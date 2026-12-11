# FocusSessionService.java · 입관 트랜잭션과 재시도

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/service/FocusSessionService.java](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionService.java)에서 확인할 수 있다.

## 역할과 변경 내용

`start()`는 사용자 행을 잠그고, 같은 기기·입관 키의 세션을 먼저 찾는다. 새 요청이면 진행 중 세션과 시작 시각·목표·장소 조합을 검사한 뒤 회차를 배정하고 두 행을 저장한다. `StartResult`는 생성 여부를 컨트롤러에 전달한다.

## 핵심 코드

```java
import jakarta.persistence.LockModeType;
import org.springframework.transaction.annotation.Transactional;

public class FocusSessionService {
    public record StartResult(FocusSession session, boolean created) {}

    @Transactional
    public StartResult start(UUID userId, StartFocusSessionRequest request) {
        User user = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
        // ... 로그인 계정 상태 확인 생략

        // 추가: 같은 키와 같은 기기의 요청은 이전 세션을 반환한다.
        FocusSession existing = focusSessionRepository.findByUser_IdAndClientKey(userId, request.clientKey())
                .orElse(null);
        if (existing != null) {
            if (!existing.getClientDeviceId().equals(request.clientDeviceId().toString())) {
                throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
            }
            return new StartResult(existing, false);
        }
        // ... 진행 중 세션 충돌과 입력값 검사 생략

        int roundNo = focusSessionRepository.findLatestRoundNo(userId) + 1;
        FocusSession session = focusSessionRepository.save(FocusSession.start(
                user, roundNo, request.clientKey(), request.kind(), request.title(), request.targetSeconds(),
                request.placeCode(), request.clientDeviceId(), startedAt, now));
        sessionEventRepository.save(SessionEvent.start(session));
        return new StartResult(session, true);
    }
}
```
