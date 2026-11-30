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

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<ApiResponse<Void>> handleValidation() {
        return failure(ErrorCode.VALIDATION_FAILED);
    }

    private ResponseEntity<ApiResponse<Void>> failure(ErrorCode code) {
        return ResponseEntity
                .status(code.status())
                .body(new ApiResponse<>(
                        false, null, new ApiResponse.ErrorBody(code.name(), code.message())));
    }
}
