package io.audita.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ApplicationConfigurationContractTest {

    @Test
    void criticalRuntimePropertiesUseExplicitEnvironmentPlaceholders() throws Exception {
        Path configPath = Path.of("src/main/resources/application.yml");
        String content = Files.readString(configPath);

        assertThat(content).contains("url: ${DATABASE_URL}");
        assertThat(content).contains("username: ${DATABASE_USERNAME}");
        assertThat(content).contains("password: ${DATABASE_PASSWORD}");
        assertThat(content).contains("secret: ${JWT_SECRET}");
        assertThat(content).contains("key: ${APP_ENCRYPTION_KEY}");
        assertThat(content)
                .contains("refresh-cookie-encryption-key: ${AUDITA_AUTH_REFRESH_COOKIE_ENCRYPTION_KEY}");
        assertThat(content).doesNotContain("secret: ${JWT_SECRET:}");
        assertThat(content)
                .doesNotContain("refresh-cookie-encryption-key: ${AUDITA_AUTH_REFRESH_COOKIE_ENCRYPTION_KEY:}");
    }
}
