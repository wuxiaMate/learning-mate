package com.wuxiamate.global.exception;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.wuxiamate.global.response.ApiResponse;

import jakarta.persistence.OptimisticLockException;
import lombok.extern.slf4j.Slf4j;

/**
 * 컨트롤러·인터셉터 예외를 공통 응답 형식으로 변환
 * - 응답 형식: { success: false, data: null, error: { code, message } }
 * - 핸들러 선택: 선언 순서 무관, 던져진 예외와 상속 거리가 가장 가까운 핸들러
 * - 로그: 4xx 미기록, 5xx만 error 로그 + 스택
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // BusinessException: 서비스 코드가 직접 던진 예외, ErrorCode의 상태·문구 그대로 응답
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException exception) {
        return failure(exception.code());
    }

    // 요청 형식 오류 → 400
    // - HttpMessageNotReadableException: 본문 JSON 깨짐, 필드 타입 불일치
    // - MethodArgumentNotValidException: @Valid 검사 실패
    // - MethodArgumentTypeMismatchException: 경로·쿼리 값 타입 불일치 (예: /api/sessions/abc 의 abc는 UUID 아님)
    // - MissingServletRequestParameterException: 필수 쿼리 파라미터 누락 (예: ?month= 없음)
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ApiResponse<Void>> handleValidation() {
        return failure(ErrorCode.VALIDATION_FAILED);
    }

    // 없는 주소 → 404
    // - NoResourceFoundException: 매핑된 컨트롤러 없음, 정적 리소스 핸들러가 마지막에 던짐 (실제 서버)
    // - NoHandlerFoundException: 정적 리소스 핸들러가 없는 환경에서 던짐 (일부 테스트 설정)
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ApiResponse<Void>> handleNotFound() {
        return failure(ErrorCode.NOT_FOUND);
    }

    // HttpRequestMethodNotSupportedException: 주소는 있으나 HTTP 메서드 불일치 (예: POST 전용에 GET) → 405
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotAllowed() {
        return failure(ErrorCode.METHOD_NOT_ALLOWED);
    }

    // 동시 수정 충돌 → 409
    // - OptimisticLockingFailureException: @Version 불일치 (같은 행을 두 요청이 동시에 수정, 나중 커밋이 실패)
    //   Spring이 JPA·Hibernate 예외를 이 타입으로 변환 (ObjectOptimisticLockingFailureException)
    // - OptimisticLockException: 변환 전 JPA 원본 예외가 그대로 올라오는 경우 대비
    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<ApiResponse<Void>> handleConcurrentModification() {
        return failure(ErrorCode.CONCURRENT_MODIFICATION);
    }

    // Exception: 위 핸들러에 걸리지 않은 나머지 전부 = 예상 못 한 버그 → 500
    // - 모든 예외의 조상이라 항상 후보지만, 더 가까운 핸들러가 있으면 그쪽이 선택됨
    // - 응답에는 고정 문구만, 원인은 서버 로그에 스택까지 기록
    // - 예외 객체를 log 마지막 인자로 넘겨야 스택 출력
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception exception) {
        log.error("처리하지 못한 예외", exception);
        return failure(ErrorCode.INTERNAL_ERROR);
    }

    // ErrorCode → 공통 응답 형식 변환 (프론트는 code로 안내 문구 선택)
    private ResponseEntity<ApiResponse<Void>> failure(ErrorCode code) {
        return ResponseEntity
                .status(code.status())
                .body(new ApiResponse<>(
                        false, null, new ApiResponse.ErrorBody(code.name(), code.message())));
    }
}
