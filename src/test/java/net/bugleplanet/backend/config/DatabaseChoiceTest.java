package net.bugleplanet.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// No application context and no Docker: the real application.properties is resolved against a fake environment, the way Spring Boot resolves it,
// so these tests guard which database the application talks to and whether a container is started.
class DatabaseChoiceTest {
    private static MockEnvironment environment() throws IOException {
        MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addLast(new PropertiesPropertySource("application",
                PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"))));
        return environment;
    }

    @Test
    void withoutTheDatabaseVariableTheComposeContainerIsUsed() throws IOException {
        MockEnvironment environment = environment();

        assertThat(environment.getProperty("app.database")).isEqualTo("local");
        assertThat(environment.getProperty("spring.docker.compose.enabled")).isEqualTo("true");
        // The container supplies its own address and password
        assertThat(environment.getProperty("spring.datasource.url")).isEmpty();
        assertThat(environment.getProperty("spring.datasource.username")).isEmpty();
        assertThat(environment.getProperty("spring.datasource.password")).isEmpty();
    }

    @Test
    void localNeedsNoConnectionValuesEvenWhenTheyAreMissing() throws IOException {
        MockEnvironment environment = environment().withProperty("DATABASE", "local");

        assertThat(environment.getProperty("spring.datasource.url")).isEmpty();
    }

    @Test
    void neonStartsNoContainerAndTakesTheConnectionFromTheEnvironment() throws IOException {
        MockEnvironment environment = environment()
                .withProperty("DATABASE", "neon")
                .withProperty("DB_URL", "jdbc:postgresql://host/db?sslmode=require")
                .withProperty("DB_USERNAME", "user")
                .withProperty("DB_PASSWORD", "secret");

        assertThat(environment.getProperty("spring.docker.compose.enabled")).isEqualTo("false");
        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://host/db?sslmode=require");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("user");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("secret");
        assertThat(environment.getProperty("spring.datasource.hikari.maximum-pool-size")).isEqualTo("5");
    }

    @Test
    void theNeonPoolSizeCanBeChanged() throws IOException {
        MockEnvironment environment = environment().withProperty("DATABASE", "neon").withProperty("DB_POOL_SIZE", "3");

        assertThat(environment.getProperty("spring.datasource.hikari.maximum-pool-size")).isEqualTo("3");
    }

    @Test
    void neonWithoutAConnectionStopsTheStartAndNamesTheMissingValue() throws IOException {
        MockEnvironment environment = environment().withProperty("DATABASE", "neon");

        assertThatThrownBy(() -> environment.getProperty("spring.datasource.url"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DB_URL");
    }

    @Test
    void theViteDevServerMayCallTheApiWithoutAnySetting() throws IOException {
        assertThat(environment().getProperty("app.cors.allowed-origins")).isEqualTo("http://localhost:5173");
    }
}
