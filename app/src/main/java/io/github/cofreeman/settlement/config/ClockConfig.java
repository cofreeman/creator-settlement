package io.github.cofreeman.settlement.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각은 이 {@link Clock}에서 얻는다. {@code LocalDateTime.now()}를 직접 부르지 않는다.
 *
 * <p>환불 가능 기간(7일), 정산 대상 날짜처럼 시각에 따라 결과가 달라지는 로직을 테스트에서
 * {@code Clock.fixed(...)}로 고정해 검증하기 위해서다. DB와 같이 UTC를 쓴다.
 */
@Configuration(proxyBeanMethods = false)
class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
