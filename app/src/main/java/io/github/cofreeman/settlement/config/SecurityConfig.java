package io.github.cofreeman.settlement.config;

import io.github.cofreeman.settlement.common.error.BusinessException;
import io.github.cofreeman.settlement.common.error.CommonErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 인증·인가 규칙.
 *
 * <ul>
 *   <li>세션을 만들지 않는다. 요청마다 {@code Authorization: Bearer <JWT>}를 검증한다.
 *       검증(서명, 만료)은 Spring Security 리소스 서버가 auth 모듈의 JwtDecoder 빈으로 한다.</li>
 *   <li>인증 없이 열어 두는 주소는 가입, 로그인, 헬스 체크뿐이다. 나머지는 모두 인증이 필요하다.</li>
 *   <li>JWT의 {@code role} 클레임을 {@code ROLE_READER} 같은 권한으로 바꾼다.</li>
 *   <li>401·403도 다른 에러와 같은 Problem Details로 응답한다. 보안 필터에서 난 예외는 컨트롤러까지 오지 않아
 *       {@code @RestControllerAdvice}가 잡지 못하므로, 예외 처리기(HandlerExceptionResolver)로 넘겨 같은 곳에서 응답을 만든다.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            exceptionResolver.resolveException(request, response, null,
                    new BusinessException(CommonErrorCode.UNAUTHORIZED));
        };
        AccessDeniedHandler forbidden = (request, response, exception) ->
                exceptionResolver.resolveException(request, response, null,
                        new BusinessException(CommonErrorCode.FORBIDDEN));

        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login").permitAll()
                        .requestMatchers("/actuator/health", "/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleClaimConverter()))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden));
        return http.build();
    }

    private static JwtAuthenticationConverter roleClaimConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
