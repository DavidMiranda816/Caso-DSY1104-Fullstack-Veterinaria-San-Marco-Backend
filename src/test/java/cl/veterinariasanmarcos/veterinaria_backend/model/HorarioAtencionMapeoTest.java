package cl.veterinariasanmarcos.veterinaria_backend.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.dialect.MySQLDialect;
import org.hibernate.engine.jdbc.connections.internal.UserSuppliedConnectionProviderImpl;
import org.hibernate.mapping.BasicValue;
import org.hibernate.type.SqlTypes;
import org.junit.jupiter.api.Test;

class HorarioAtencionMapeoTest {

    @Test
    void diaSemanaUsaTinyintYConservaIntegerSinConexionJdbc() {
        try (StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.DIALECT, MySQLDialect.class)
                .applySetting(AvailableSettings.ALLOW_METADATA_ON_BOOT, false)
                .applySetting(AvailableSettings.CONNECTION_PROVIDER, UserSuppliedConnectionProviderImpl.class)
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "none")
                .build()) {
            var metadata = new MetadataSources(registry)
                    .addAnnotatedClass(HorarioAtencion.class)
                    .buildMetadata();
            var propiedad = metadata.getEntityBinding(HorarioAtencion.class.getName()).getProperty("diaSemana");
            var valor = assertInstanceOf(BasicValue.class, propiedad.getValue());
            var tipo = valor.resolve();

            assertEquals("dia_semana", valor.getColumns().getFirst().getName());
            assertEquals(SqlTypes.TINYINT, tipo.getJdbcType().getJdbcTypeCode());
            assertEquals(Integer.class, tipo.getDomainJavaType().getJavaTypeClass());
        }
    }
}
