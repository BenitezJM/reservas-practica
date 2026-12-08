package com.reservas.practica;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Contenedor PostgreSQL compartido por los tests de integración.
 *
 * <p>Al declararlo como bean con {@link ServiceConnection}, Spring Boot gestiona su
 * ciclo de vida junto con el contexto de test. Como los tests que importan esta
 * configuración comparten el mismo contexto cacheado, también comparten un único
 * contenedor (ver documentación de Spring Boot sobre Testcontainers).</p>
 */
@Profile("!test")
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>("postgres:17-alpine");
    }
}
