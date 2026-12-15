package io.github.cofreeman.settlement.auth.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 가입·로그인·내 정보 API (docs/api.md).
 *
 * <p>요청한 회원은 JWT의 {@code sub}에서 꺼낸다. 요청 본문의 회원 ID는 받지 않는다.
 */
@RestController
class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/auth/signup")
    ResponseEntity<MemberResponse> signUp(@Valid @RequestBody SignUpRequest request) {
        Member member = authService.signUp(request.email(), request.password(), request.name());
        return ResponseEntity.created(URI.create("/api/members/me")).body(MemberResponse.from(member));
    }

    @PostMapping("/api/auth/login")
    LoginResponse login(@Valid @RequestBody LoginRequest request) {
        JwtIssuer.IssuedToken token = authService.login(request.email(), request.password());
        return new LoginResponse(token.value(), "Bearer", token.expiresInSeconds());
    }

    @GetMapping("/api/members/me")
    MemberResponse me(@AuthenticationPrincipal Jwt jwt) {
        return MemberResponse.from(authService.getMember(Long.parseLong(jwt.getSubject())));
    }

    record SignUpRequest(
            @NotBlank(message = "필수입니다.") @Email(message = "이메일 형식이 아닙니다.") @Size(max = 255, message = "255자 이하여야 합니다.")
            String email,
            @NotBlank(message = "필수입니다.") @Size(min = 8, max = 64, message = "8자 이상 64자 이하여야 합니다.")
            String password,
            @NotBlank(message = "필수입니다.") @Size(max = 50, message = "50자 이하여야 합니다.")
            String name) {
    }

    record LoginRequest(
            @NotBlank(message = "필수입니다.") String email,
            @NotBlank(message = "필수입니다.") String password) {
    }

    record LoginResponse(String accessToken, String tokenType, long expiresIn) {
    }

    record MemberResponse(Long id, String email, String name, Role role, Instant createdAt) {

        static MemberResponse from(Member member) {
            return new MemberResponse(
                    member.getId(), member.getEmail(), member.getName(), member.getRole(), member.getCreatedAt());
        }
    }
}
