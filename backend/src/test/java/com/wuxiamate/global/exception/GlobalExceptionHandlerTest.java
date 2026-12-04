package com.wuxiamate.global.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 예외 종류별 공통 응답 형식·상태 코드 검증
 * - @WebMvcTest: DB 없이 웹 계층(인터셉터·ControllerAdvice 포함)만 로드
 * - ThrowingController: 일부러 예외를 던지는 테스트 전용 컨트롤러
 * - /test/** 경로: 로그인 인터셉터(/api/**) 대상 아님
 */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ThrowingController.class)
@Import(GlobalExceptionHandlerTest.ThrowingController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 직접_던진_BusinessException은_ErrorCode의_상태와_코드로_응답한다() throws Exception {
        expectError(mockMvc.perform(get("/test/business")), 409, "NICKNAME_TAKEN");
    }

    @Test
    void 주소의_UUID_형식이_틀리면_400() throws Exception {
        expectError(mockMvc.perform(get("/test/items/abc")), 400, "VALIDATION_FAILED");
    }

    @Test
    void 필수_쿼리_파라미터가_없으면_400() throws Exception {
        expectError(mockMvc.perform(get("/test/search")), 400, "VALIDATION_FAILED");
    }

    @Test
    void 깨진_JSON을_보내면_400() throws Exception {
        expectError(
                mockMvc.perform(post("/test/body").contentType("application/json").content("{ 깨진 json")),
                400, "VALIDATION_FAILED");
    }

    @Test
    void 없는_주소면_404() throws Exception {
        expectError(mockMvc.perform(get("/test/nope")), 404, "NOT_FOUND");
    }

    @Test
    void 지원하지_않는_메서드면_405() throws Exception {
        expectError(mockMvc.perform(get("/test/body")), 405, "METHOD_NOT_ALLOWED");
    }

    @Test
    void 예상하지_못한_예외는_500이고_내부_메시지를_내보내지_않는다() throws Exception {
        expectError(mockMvc.perform(get("/test/bug")), 500, "INTERNAL_ERROR")
                .andExpect(jsonPath("$.error.message").value("잠시 후 다시 시도해 주세요."));
    }

    @Test
    void 동시_수정_충돌이면_409() throws Exception {
        expectError(mockMvc.perform(get("/test/stale")), 409, "CONCURRENT_MODIFICATION");
        expectError(mockMvc.perform(get("/test/stale-jpa")), 409, "CONCURRENT_MODIFICATION");
    }

    @Test
    void 로그인하지_않고_api를_부르면_없는_주소여도_401() throws Exception {
        // 인터셉터가 핸들러 탐색보다 먼저 차단 → 비로그인 상태에서 주소 존재 여부 노출 안 됨
        expectError(mockMvc.perform(get("/api/nope")), 401, "UNAUTHENTICATED");
    }

    private ResultActions expectError(ResultActions result, int httpStatus, String code) throws Exception {
        return result
                .andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.error.code").value(code));
    }

    // 일부러 예외를 던지는 테스트 전용 컨트롤러
    @RestController
    static class ThrowingController {

        @GetMapping("/test/business")
        void business() {
            throw new BusinessException(ErrorCode.NICKNAME_TAKEN);
        }

        @GetMapping("/test/items/{id}")
        void item(@PathVariable UUID id) {
        }

        @GetMapping("/test/search")
        void search(@RequestParam String month) {
        }

        @PostMapping("/test/body")
        void body(@org.springframework.web.bind.annotation.RequestBody Payload payload) {
        }

        @GetMapping("/test/bug")
        void bug() {
            throw new IllegalStateException("비밀번호=1234 같은 내부 정보");
        }

        // Spring이 변환한 예외 (실제 서비스에서 주로 발생하는 형태)
        @GetMapping("/test/stale")
        void stale() {
            throw new org.springframework.orm.ObjectOptimisticLockingFailureException(Object.class, 1);
        }

        // 변환 전 JPA 원본 예외
        @GetMapping("/test/stale-jpa")
        void staleJpa() {
            throw new jakarta.persistence.OptimisticLockException();
        }

        record Payload(String name) {
        }
    }
}
