package com.example.books;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base de datos de las pruebas.
 * <ul>
 *   <li>Por defecto, un PostgreSQL desechable con Testcontainers (requiere Docker).</li>
 *   <li>Con la variable TEST_DB_URL, un PostgreSQL ya instalado. Usuario y contraseña van en
 *       TEST_DB_USERNAME y TEST_DB_PASSWORD. Las pruebas borran datos, por eso la base debe
 *       terminar en {@code _test}.</li>
 * </ul>
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabaseConfiguration {

    @Bean
    @ServiceConnection
    @ConditionalOnExpression("'${TEST_DB_URL:}'.isEmpty()")
    PostgreSQLContainer postgres() {
        // Locale C: el caso más restrictivo para mayúsculas, acentos y orden
        return new PostgreSQLContainer("postgres:18")
                .withEnv("POSTGRES_INITDB_ARGS", "--encoding=UTF8 --locale=C");
    }

    @Bean
    @ConditionalOnExpression("!'${TEST_DB_URL:}'.isEmpty()")
    String localDatabaseGuard(@Value("${TEST_DB_URL}") String url) {
        String database = url.replaceFirst("\\?.*$", "").replaceFirst("^.*/", "");
        if (!database.endsWith("_test")) {
            throw new IllegalStateException("TEST_DB_URL debe apuntar a una base cuyo nombre termine en _test; "
                    + "las pruebas borran datos. Recibido: " + database);
        }
        return database;
    }
}
