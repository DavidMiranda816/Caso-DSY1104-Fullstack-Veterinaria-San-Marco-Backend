package cl.veterinariasanmarcos.veterinaria_backend.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.dialect.MySQLDialect;
import org.hibernate.engine.jdbc.connections.internal.UserSuppliedConnectionProviderImpl;
import org.hibernate.mapping.Column;
import org.hibernate.mapping.ToOne;
import org.junit.jupiter.api.Test;

class HistorialClinicoMapeoTest {

    @Test
    void construyeMetadatosMySqlSinConexionYConUnSoloEscritorPorColumna() {
        try (StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.DIALECT, MySQLDialect.class)
                .applySetting(AvailableSettings.ALLOW_METADATA_ON_BOOT, false)
                .applySetting(AvailableSettings.CONNECTION_PROVIDER, UserSuppliedConnectionProviderImpl.class)
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "none")
                .build()) {
            var metadata = new MetadataSources(registry)
                    .addAnnotatedClasses(AtencionClinica.class, MedicamentoIndicado.class, VacunaAdministrada.class,
                            Mascota.class, EspecieMascota.class, Solicitud.class, Usuario.class, Servicio.class,
                            CategoriaServicio.class, EspecieServicio.class)
                    .buildMetadata();

            try (SessionFactory factory = metadata.buildSessionFactory()) {
                for (var clase : List.of(MedicamentoIndicado.class, VacunaAdministrada.class)) {
                    assertEquals(clase, factory.getMetamodel().entity(clase).getJavaType());
                    var entidad = metadata.getEntityBinding(clase.getName());
                    var referencia = entidad.getProperty("referenciaOriginal");
                    var idOriginal = entidad.getProperty("referenciaOriginalId");
                    var atencion = entidad.getProperty("atencion");

                    var asociacion = assertInstanceOf(ToOne.class, referencia.getValue());
                    assertEquals(entidad.getEntityName(), asociacion.getReferencedEntityName());
                    var propiedadReferenciada = asociacion.getReferencedPropertyName();
                    assertNotNull(propiedadReferenciada);
                    var columnasLocales = asociacion.getColumns();
                    var columnasReferenciadas = entidad.getReferencedProperty(propiedadReferenciada).getColumns();
                    assertEquals(2, columnasLocales.size());
                    assertEquals(2, columnasReferenciadas.size());
                    // Hibernate aplica el mismo orden a ambos lados de la asociación.
                    Map<String, String> correspondencia = new HashMap<>();
                    for (int i = 0; i < columnasLocales.size(); i++) {
                        correspondencia.put(columnasLocales.get(i).getName(), columnasReferenciadas.get(i).getName());
                    }
                    assertEquals(Map.of("referencia_original_id", "id", "atencion_id", "atencion_id"),
                            correspondencia, clase.getSimpleName());

                    assertFalse(referencia.isInsertable());
                    assertFalse(referencia.isUpdatable());
                    assertEquals(List.of("referencia_original_id"),
                            idOriginal.getColumns().stream().map(Column::getName).toList());
                    assertTrue(idOriginal.isInsertable());
                    assertFalse(idOriginal.isUpdatable());
                    assertEquals(List.of("atencion_id"),
                            atencion.getColumns().stream().map(Column::getName).toList());
                    assertTrue(atencion.isInsertable());
                    assertFalse(atencion.isUpdatable());
                }
            }
        }
    }
}
