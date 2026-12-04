package com.wuxiamate.global.exception;

import org.hibernate.exception.ConstraintViolationException;

/**
 * DB 제약 위반 예외에서 위반된 제약 이름 추출
 * - 용도: UNIQUE·CHECK 위반을 제약별 오류 코드로 변환 (예: uk_users_nickname_lower → NICKNAME_TAKEN)
 * - 제약 이름은 마이그레이션 SQL의 CONSTRAINT·INDEX 이름과 같음
 *
 * <p>예외 구조 (바깥 → 안쪽, getCause()로 한 단계씩)
 * <pre>
 * DataIntegrityViolationException   ← Spring, 서비스에서 catch하는 예외
 *   └ ConstraintViolationException  ← Hibernate, 제약 이름 보관
 *       └ SQLException              ← JDBC 드라이버, DB 원본 오류
 * </pre>
 * - 바깥 예외에는 제약 이름이 없음 → 안쪽 Hibernate 예외까지 내려가서 추출
 */
public final class ConstraintViolations {

    private ConstraintViolations() {
    }

    // 위반된 제약 이름, 제약 위반이 아니면 null
    public static String nameOf(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return violation.getConstraintName();
            }
        }
        return null;
    }
}
