package com.wuxiamate.global.validation;

/**
 * 입력 길이 한도 (글자 수 = 코드 포인트 기준)
 * - DTO 검증(@TextLength)과 DB 컬럼 길이의 기준값
 * - 프론트 입력칸 최대 길이도 같은 값 사용 (frontend/src/lib/inputLimits.js)
 * - 값 변경 시 DB 컬럼(VARCHAR(n), CHECK)도 함께 변경
 */
public final class InputLimits {

    public static final int NICKNAME_MIN = 2;
    public static final int NICKNAME_MAX = 12;
    public static final int SUBJECT_NAME_MAX = 40;
    public static final int EXAM_NAME_MAX = 40;
    public static final int PLAN_TITLE_MAX = 100;
    public static final int EVENT_TITLE_MAX = 100;
    public static final int SESSION_TITLE_MAX = 100;
    public static final int ROOM_NAME_MAX = 40;

    private InputLimits() {
    }
}
