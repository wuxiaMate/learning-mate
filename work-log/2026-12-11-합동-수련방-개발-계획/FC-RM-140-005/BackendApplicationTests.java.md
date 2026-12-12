# BackendApplicationTests.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/BackendApplicationTests.java)

Flyway 적용 후 초대 코드 열이 사라지고 멤버십 연결 열이 남는지 확인한다.

```java
class BackendApplicationTests {
    // ... 기존 구현 생략
    assertThat(jdbcTemplate.queryForList("""
            SELECT column_name FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'room_participations'
            """, String.class)).contains("member_id").doesNotContain("invite_id");
}
```
