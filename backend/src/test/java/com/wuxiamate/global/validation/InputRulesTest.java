package com.wuxiamate.global.validation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * 입력 공통 규칙 검증
 * - JSON 문자열 앞뒤 공백 자동 제거 (StripStringDeserializer)
 * - 코드 포인트 기준 글자 수 검사 (@TextLength)
 * - EchoController: 받은 값을 그대로 돌려주는 테스트 전용 컨트롤러
 */
@WebMvcTest(controllers = InputRulesTest.EchoController.class)
@Import(InputRulesTest.EchoController.class)
class InputRulesTest {

    @Autowired
    private MockMvc mockMvc;

    private ResultActions send(String json) throws Exception {
        return mockMvc.perform(post("/test/input").contentType("application/json").content(json));
    }

    @Test
    void 앞뒤_공백은_제거되고_가운데_공백은_유지() throws Exception {
        send("{\"nickname\": \"  청운 검객 \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("청운 검객"));
    }

    @Test
    void 목록_안의_문자열도_공백_제거() throws Exception {
        send("{\"nickname\": \"청운\", \"tags\": [\" 기출 \", \"오답\\t\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[0]").value("기출"))
                .andExpect(jsonPath("$.tags[1]").value("오답"));
    }

    @Test
    void 공백만_입력하면_0자라_400() throws Exception {
        send("{\"nickname\": \"     \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }

    @Test
    void 값이_없으면_400() throws Exception {
        send("{}").andExpect(status().isBadRequest());
    }

    @Test
    void 이모지는_1자로_계산() throws Exception {
        // 이모지 2개 = 코드 포인트 2개 (UTF-16으로는 4) → 최소 2자 통과
        send("{\"nickname\": \"🐉🐉\"}").andExpect(status().isOk());
    }

    @Test
    void 최대_글자_수까지_허용_초과하면_400() throws Exception {
        send("{\"nickname\": \"가나다라마바사아자차카타\"}").andExpect(status().isOk());
        send("{\"nickname\": \"가나다라마바사아자차카타파\"}").andExpect(status().isBadRequest());
    }

    @Test
    void 최소_글자_수_미만이면_400() throws Exception {
        send("{\"nickname\": \"가\"}").andExpect(status().isBadRequest());
    }

    // 받은 값을 그대로 응답하는 테스트 전용 컨트롤러
    @RestController
    static class EchoController {

        @PostMapping("/test/input")
        Input echo(@Valid @RequestBody Input input) {
            return input;
        }

        record Input(
                @NotNull @TextLength(min = InputLimits.NICKNAME_MIN, max = InputLimits.NICKNAME_MAX) String nickname,
                List<String> tags) {
        }
    }
}
