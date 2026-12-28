package com.rentsafe.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ProdProfileConfigTest {

    @Test
    void shouldLoadHardenedProductionDefaultsWithoutHardcodedSecrets() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-prod.yml"));
        Properties props = yaml.getObject();

        assertThat(props).isNotNull();
        assertThat(props.getProperty("app.security.jwt.allow-ephemeral-secret")).isEqualTo("false");
        assertThat(props.getProperty("app.security.jwt.secret")).isEqualTo("${JWT_SECRET}");
        assertThat(props.getProperty("server.shutdown")).isEqualTo("graceful");
        assertThat(props.getProperty("server.error.include-stacktrace")).isEqualTo("never");
        assertThat(props.getProperty("management.endpoint.health.probes.enabled")).isEqualTo("true");
        assertThat(props.getProperty("management.endpoint.health.show-details")).isEqualTo("never");
        assertThat(props.getProperty("logging.pattern.console")).contains("%X{requestId");
    }
}
