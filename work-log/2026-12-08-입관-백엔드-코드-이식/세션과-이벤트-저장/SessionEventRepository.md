# SessionEventRepository.java · 이벤트 저장소

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/repository/SessionEventRepository.java](../../../backend/src/main/java/com/wuxiamate/focus/repository/SessionEventRepository.java)에서 확인할 수 있다.

## 역할과 변경 내용

기존 Spring Data JPA `save()`를 사용해 이벤트 행을 저장한다.

## 핵심 코드

```java
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.wuxiamate.focus.entity.SessionEvent;

// 수정: 이벤트 기본 키 타입이 UUID다.
public interface SessionEventRepository extends JpaRepository<SessionEvent, UUID> {
}
```
