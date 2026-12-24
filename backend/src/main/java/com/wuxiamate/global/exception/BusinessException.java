package com.wuxiamate.global.exception;

public class BusinessException extends RuntimeException {

    private final ErrorCode code;
    private final transient Object details;

    /** 1. 오류 코드에 해당하는 공통 예외 생성 */
    public BusinessException(ErrorCode code) {
        this(code, null);
    }

    /** 1. 오류 코드에 화면 안내용 상세 데이터 추가 */
    public BusinessException(ErrorCode code, Object details) {
        super(code.message());
        this.code = code;
        this.details = details;
    }

    public ErrorCode code() {
        return code;
    }

    /** 1. 화면에 전달할 오류 상세 데이터 반환 */
    public Object details() {
        return details;
    }
}
