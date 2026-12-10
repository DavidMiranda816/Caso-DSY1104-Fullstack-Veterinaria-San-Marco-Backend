package cl.veterinariasanmarcos.veterinaria_backend.services;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;

/** Fija la configuración segura antes de crear DataSource o ejecutar Flyway. */
final class LocalMySqlIntegrationSafety
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    private static final String URL =
            "jdbc:mysql://127.0.0.1:3307/solicitudes_api_test?allowPublicKeyRetrieval=true&useSSL=false";

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                "spring.datasource.url=" + URL,
                "spring.datasource.username=solicitudes_test",
                "spring.datasource.password=${SOLICITUDES_TEST_DB_PASSWORD:}",
                "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
                "spring.flyway.enabled=false",
                "spring.sql.init.mode=never",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.jpa.open-in-view=false");

        String actual = context.getEnvironment().getProperty("spring.datasource.url");
        if (!URL.equals(actual) || !actual.startsWith("jdbc:mysql://127.0.0.1:3307/solicitudes_api_test?")) {
            throw new IllegalStateException("Integración rechazada: solo se permite MySQL local dedicado en 127.0.0.1:3307");
        }
        if (!"false".equals(context.getEnvironment().getProperty("spring.flyway.enabled"))) {
            throw new IllegalStateException("Integración rechazada: Flyway debe permanecer desactivado");
        }
    }
}
