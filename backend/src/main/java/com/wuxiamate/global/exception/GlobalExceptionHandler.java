package com.wuxiamate.global.exception;

import com.wuxiamate.global.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException exception) {
        return failure(exception.code());
    }

    // JSON을 요청 객체로 변환할 수 없거나 @Valid 검사에 실패한 요청을 400 응답으로 바꾼다.
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<ApiResponse<Void>> handleValidation() {
        return failure(ErrorCode.VALIDATION_FAILED);
    }

    // 오류 코드의 HTTP 상태와 메시지를 공통 응답 형식에 담는다. Vue는 error.message를 읽어 화면에 표시한다.
    private ResponseEntity<ApiResponse<Void>> failure(ErrorCode code) {
        return ResponseEntity
                .status(code.status())
                .body(new ApiResponse<>(
                        false, null, new ApiResponse.ErrorBody(code.name(), code.message())));
    }
}
