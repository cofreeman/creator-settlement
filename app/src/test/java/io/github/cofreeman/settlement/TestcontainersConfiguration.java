package io.github.cofreeman.settlement;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 통합 테스트용 MySQL. 테스트가 시작될 때 Docker로 띄우고 끝나면 내린다.
 *
 * <p>{@code @ServiceConnection}이 컨테이너의 주소·계정을 datasource 설정으로 넣어 준다.
 * 이 설정을 {@code @Import}한 테스트들은 같은 스프링 컨텍스트를 재사용하므로 컨테이너도 하나만 뜬다.
 *
 * <p>이미지 버전은 compose.yaml과 맞춘다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final String MYSQL_IMAGE = "mysql:9.7";

    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return new MySQLContainer(MYSQL_IMAGE);
    }
}
