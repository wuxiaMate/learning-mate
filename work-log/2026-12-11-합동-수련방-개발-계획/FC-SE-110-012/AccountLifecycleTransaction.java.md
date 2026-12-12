# AccountLifecycleTransaction.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/AccountLifecycleTransaction.java)

다른 요청이 후임자 행을 사용 중이면 MySQL 잠금 오류를 판별하고 이전 변경이 롤백된 뒤 다시 시도한다.

```java
@Component
@RequiredArgsConstructor
class AccountLifecycleTransaction {
    <T> T run(Supplier<T> work) {
        boolean independent = !TransactionSynchronizationManager.isActualTransactionActive();
        for (int attempt = 1; ; attempt++) {
            try {
                return transaction.execute(status -> work.get());
            } catch (DataAccessException failure) {
                if (!independent || attempt >= MAX_ATTEMPTS || !retryableLockFailure(failure)) throw failure;
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(50L * attempt));
            }
        }
    }
}
```
