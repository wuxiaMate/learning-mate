# application-test.yml

테스트에서 정기 실행을 끄고 필요할 때 같은 스케줄 작업을 호출한다. [원본 파일](../../../backend/src/test/resources/application-test.yml)

```yaml
# 수정
spring:
  datasource:
    url: ${TEST_DB_URL:jdbc:mysql://127.0.0.1:3306/wuxiamate_test}
    username: ${TEST_DB_USERNAME:wuxiamate}
    password: ${TEST_DB_PASSWORD:wuxiamate}

app:
  focus:
    auto-end-cron: "-"
```
