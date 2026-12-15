package io.github.cofreeman.settlement.auth.internal;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 설정 (application.yml의 {@code jwt.*}).
 *
 * @param secret         HS256 서명 키. 32바이트(256비트) 이상이어야 한다. 짧으면 앱이 시작하지 않는다
 * @param accessTokenTtl 액세스 토큰 유효 시간
 */
@ConfigurationProperties("jwt")
record JwtProperties(String secret, Duration accessTokenTtl) {

    static final int MIN_SECRET_BYTES = 32;

    JwtProperties {
        Objects.requireNonNull(secret, "jwt.secret");
        Objects.requireNonNull(accessTokenTtl, "jwt.access-token-ttl");
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("jwt.secret은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다.");
        }
        if (accessTokenTtl.isNegative() || accessTokenTtl.isZero()) {
            throw new IllegalArgumentException("jwt.access-token-ttl은 0보다 커야 합니다.");
        }
    }
}
