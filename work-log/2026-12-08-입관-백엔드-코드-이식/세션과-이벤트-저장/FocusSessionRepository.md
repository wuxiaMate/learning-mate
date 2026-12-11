# FocusSessionRepository.java · 세션·회차 조회

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/repository/FocusSessionRepository.java](../../../backend/src/main/java/com/wuxiamate/focus/repository/FocusSessionRepository.java)에서 확인할 수 있다.

## 역할과 변경 내용

`findByUser_IdAndClientKey()`는 사용자 범위에서 재시도를 조회한다. `existsByUser_IdAndStatus()`는 진행 중 수련을 확인한다. `findLatestRoundNo()`는 다음 회차를 정하기 위해 해당 사용자의 최대 회차를 조회한다.

## 핵심 코드

```java
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
// ... 조회·도메인 import 생략

public interface FocusSessionRepository extends JpaRepository<FocusSession, UUID> {
    // 추가: 같은 사용자의 입관 재시도를 찾는다.
    Optional<FocusSession> findByUser_IdAndClientKey(UUID userId, UUID clientKey);

    boolean existsByUser_IdAndStatus(UUID userId, SessionStatus status);

    @Query("select coalesce(max(fs.roundNo), 0) from FocusSession fs where fs.user.id = :userId")
    int findLatestRoundNo(@Param("userId") UUID userId);
}
```
