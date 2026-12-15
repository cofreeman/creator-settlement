package io.github.cofreeman.settlement.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.cofreeman.settlement.common.error.BusinessException;
import io.github.cofreeman.settlement.common.error.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 에러 응답이 ADR-0003의 모양(Problem Details + code)으로 나가는지 확인한다.
 * 실제 기능 컨트롤러 대신 테스트용 컨트롤러만 불러와 예외를 던진다.
 * 인증은 이 테스트의 관심사가 아니므로 보안 필터를 끈다(401·403 응답은 AuthApiTest가 확인한다).
 */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void 업무_예외는_에러_코드의_상태와_코드로_응답한다() throws Exception {
        mockMvc.perform(get("/test/business"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value("잔액이 부족합니다."))
                .andExpect(jsonPath("$.instance").value("/test/business"))
                .andExpect(jsonPath("$.code").value("TEST_INSUFFICIENT_BALANCE"));
    }

    @Test
    void 업무_예외에_상세_메시지를_주면_그것을_detail로_쓴다() throws Exception {
        mockMvc.perform(get("/test/business-with-detail"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("잔액이 1,000원 부족합니다."))
                .andExpect(jsonPath("$.code").value("TEST_INSUFFICIENT_BALANCE"));
    }

    @Test
    void 검증_실패는_400과_필드별_이유로_응답한다() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": -1}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("COMMON_INVALID_REQUEST"))
                .andExpect(jsonPath("$.instance").value("/test/validation"))
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[?(@.field == 'episodeId')].reason").value("필수입니다."))
                .andExpect(jsonPath("$.errors[?(@.field == 'amount')].reason").value("0보다 커야 합니다."));
    }

    @Test
    void 깨진_JSON은_400으로_응답한다() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_INVALID_REQUEST"));
    }

    @Test
    void 없는_주소는_404로_응답한다() throws Exception {
        mockMvc.perform(get("/no-such-path"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("COMMON_NOT_FOUND"))
                .andExpect(jsonPath("$.instance").value("/no-such-path"));
    }

    @Test
    void 지원하지_않는_메서드는_405와_요청_오류_코드로_응답한다() throws Exception {
        mockMvc.perform(post("/test/business"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("COMMON_INVALID_REQUEST"));
    }

    @Test
    void 예상하지_못한_예외는_500으로_응답하고_내부_메시지를_숨긴다() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("COMMON_INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("서버 오류가 발생했습니다."))
                .andExpect(jsonPath("$.instance").value("/test/unexpected"))
                .andExpect(content().string(not(containsString("secret_table"))));
    }

    enum TestErrorCode implements ErrorCode {
        INSUFFICIENT_BALANCE;

        @Override
        public String code() {
            return "TEST_" + name();
        }

        @Override
        public int httpStatus() {
            return 409;
        }

        @Override
        public String defaultMessage() {
            return "잔액이 부족합니다.";
        }
    }

    record ValidationRequest(
            @NotNull(message = "필수입니다.") Long episodeId,
            @Positive(message = "0보다 커야 합니다.") Long amount) {
    }

    @RestController
    static class TestController {

        @GetMapping("/test/business")
        void business() {
            throw new BusinessException(TestErrorCode.INSUFFICIENT_BALANCE);
        }

        @GetMapping("/test/business-with-detail")
        void businessWithDetail() {
            throw new BusinessException(TestErrorCode.INSUFFICIENT_BALANCE, "잔액이 1,000원 부족합니다.");
        }

        @PostMapping("/test/validation")
        void validation(@Valid @RequestBody ValidationRequest request) {
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("SELECT * FROM secret_table");
        }
    }
}
