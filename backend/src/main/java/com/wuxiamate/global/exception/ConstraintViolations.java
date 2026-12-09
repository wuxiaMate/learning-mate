package com.wuxiamate.global.exception;

import java.sql.SQLException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** MySQL 중복 키 오류에서 유니크 인덱스 이름 추출. */
public final class ConstraintViolations {

    private static final int DUPLICATE_ENTRY = 1062;
    private static final Pattern KEY_NAME = Pattern.compile("for key '([^']+)'$");

    private ConstraintViolations() {
    }

    public static String nameOf(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException && sqlException.getErrorCode() == DUPLICATE_ENTRY
                    && sqlException.getMessage() != null) {
                Matcher matcher = KEY_NAME.matcher(sqlException.getMessage());
                if (matcher.find()) {
                    String key = matcher.group(1);
                    return key.substring(key.lastIndexOf('.') + 1);
                }
            }
        }
        return null;
    }
}
