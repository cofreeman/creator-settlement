package io.github.cofreeman.settlement.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.github.cofreeman.settlement.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 회원 가입·로그인·JWT 인증을 실제 MySQL(Testcontainers)과 보안 필터까지 포함해 확인한다.
 * 테스트끼리 데이터가 섞이지 않게 테스트마다 다른 이메일을 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthApiTest {

    private static final String PASSWORD = "password1234";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtEncoder jwtEncoder;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void 가입하면_201과_회원_정보를_돌려주고_비밀번호는_해시로_저장한다() throws Exception {
        String email = newEmail();

        signUp(email, PASSWORD, "독자")
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/members/me"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("READER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String storedHash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM member WHERE email = ?", String.class, email);
        assertThat(storedHash).startsWith("{bcrypt}").doesNotContain(PASSWORD);
    }

    @Test
    void 이메일은_소문자로_저장해서_대소문자만_다른_주소로_다시_가입할_수_없다() throws Exception {
        String email = newEmail();
        signUp(email, PASSWORD, "독자").andExpect(status().isCreated());

        signUp(email.toUpperCase(), PASSWORD, "독자")
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTH_EMAIL_DUPLICATED"));
    }

    @Test
    void 가입_요청_값이_틀리면_400과_필드별_이유를_돌려준다() throws Exception {
        signUp("not-an-email", "short", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void 로그인하면_액세스_토큰을_발급하고_그_토큰으로_내_정보를_조회한다() throws Exception {
        String email = newEmail();
        signUp(email, PASSWORD, "독자").andExpect(status().isCreated());

        String token = login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(token, "$.accessToken");

        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("READER"));
    }

    @Test
    void 비밀번호가_틀린_경우와_없는_이메일은_같은_응답을_준다() throws Exception {
        String email = newEmail();
        signUp(email, PASSWORD, "독자").andExpect(status().isCreated());

        String wrongPassword = login(email, "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_CREDENTIALS"))
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = login(newEmail(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    void 토큰이_없으면_401_Problem_Details로_응답한다() throws Exception {
        mockMvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("COMMON_UNAUTHORIZED"))
                .andExpect(jsonPath("$.instance").value("/api/members/me"));
    }

    @Test
    void 다른_키로_서명한_토큰은_401이다() throws Exception {
        long memberId = signUpAndGetId();
        // 같은 회원·같은 만료 시각으로 서버 키로 서명하면 통과한다 (대조군)
        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + encode(jwtEncoder, memberId, Instant.now().plusSeconds(3600))))
                .andExpect(status().isOk());

        JwtEncoder forger = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                "another-secret-key-of-at-least-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        String forged = encode(forger, memberId, Instant.now().plusSeconds(3600));

        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("COMMON_UNAUTHORIZED"));
    }

    @Test
    void 만료된_토큰은_401이다() throws Exception {
        long memberId = signUpAndGetId();
        String expired = encode(jwtEncoder, memberId, Instant.now().minusSeconds(1));

        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("COMMON_UNAUTHORIZED"));
    }

    @Test
    void 헬스_체크는_토큰_없이_열려_있다() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private ResultActions signUp(String email, String password, String name) throws Exception {
        return mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "name": "%s"}
                        """.formatted(email, password, name)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    private long signUpAndGetId() throws Exception {
        String body = signUp(newEmail(), PASSWORD, "독자")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String newEmail() {
        return "reader-" + UUID.randomUUID() + "@example.com";
    }

    private static String encode(JwtEncoder encoder, long memberId, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(memberId))
                .claim("role", "READER")
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
