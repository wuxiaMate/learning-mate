# pom.xml

[원본 파일](../../../backend/pom.xml)

기존 로그인 체계에 영향 없이 방 비밀번호를 BCrypt로 해시하는 라이브러리를 추가했다.

```xml
<!-- 추가 · 비밀번호 해시 -->
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-crypto</artifactId>
</dependency>
```
