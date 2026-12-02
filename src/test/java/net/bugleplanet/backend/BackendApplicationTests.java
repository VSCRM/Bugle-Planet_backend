package net.bugleplanet.backend;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BackendApplicationTests {
    @Test
    void contextLoads() {}

    @Test
    void usesLog4j2InsteadOfLogback() {
        assertThat(LoggerFactory.getILoggerFactory().getClass().getName()).containsIgnoringCase("log4j");
    }
}
