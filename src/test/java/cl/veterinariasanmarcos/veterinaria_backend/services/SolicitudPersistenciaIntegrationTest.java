package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

/**
 * No ejecutar hasta autorizar una instancia MySQL local dedicada en el puerto 3307,
 * con el esquema V1-V7 preparado y una cuenta limitada a solicitudes_api_test.
 * No toma DB_URL/DB_USERNAME/DB_PASSWORD ni importa application.properties.
 * Flyway permanece desactivado y Hibernate solo valida el esquema.
 */
@EnabledIfSystemProperty(named = "solicitudes.integration.enabled", matches = "true")
@SpringBootTest(classes = SolicitudPersistenciaIntegrationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
            "spring.config.location=optional:classpath:/solicitudes-integration-isolated.properties",
            "spring.datasource.url=jdbc:mysql://127.0.0.1:3307/solicitudes_api_test?allowPublicKeyRetrieval=true&useSSL=false",
            "spring.datasource.username=solicitudes_test",
            "spring.datasource.password=${SOLICITUDES_TEST_DB_PASSWORD:}",
            "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false"
        })
class SolicitudPersistenciaIntegrationTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = Solicitud.class)
    @EnableJpaRepositories(basePackageClasses = SolicitudRepository.class)
    @Import({SolicitudService.class, SolicitudMapper.class})
    static class Config { }

    @Autowired private SolicitudService service;
    @Autowired private SolicitudRepository solicitudes;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private PlatformTransactionManager transactionManager;
    private final List<Long> ids = new ArrayList<>();
    private Usuario cliente;

    @BeforeEach
    void crearClienteDePrueba() {
        cliente = usuarios.saveAndFlush(Usuario.builder().nombre("Cliente de prueba")
                .correo(UUID.randomUUID() + "@ejemplo.cl").passwordHash("hash-solo-pruebas")
                .rol("CLIENTE").activo(true).fechaCreacion(LocalDateTime.now()).build());
    }

    @AfterEach
    void limpiarSoloDatosDeEstaPrueba() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            solicitudes.deleteAllById(ids);
            solicitudes.flush();
            if (cliente != null) {
                usuarios.deleteById(cliente.getId());
            }
        });
    }

    @Test
    void persisteRelacionFechasEstadoVersionYEliminaSinBorrarUsuario() {
        Long id = crearCita();
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            Solicitud guardada = em.find(Solicitud.class, id);
            assertEquals(cliente.getId(), guardada.getCliente().getId());
            assertEquals("Firulais", guardada.getMascota());
            assertEquals(EstadoSolicitud.PENDIENTE, guardada.getEstado());
            assertNotNull(guardada.getFechaCreacion());
            assertEquals(guardada.getFechaCreacion(), guardada.getFechaActualizacion());
            assertEquals(0L, guardada.getVersion());
            LocalDateTime creacion = guardada.getFechaCreacion();
            var cambio = new SolicitudEstadoRequest();
            cambio.setEstado(EstadoSolicitud.CONFIRMADA);
            service.cambiarEstado(id, cambio, actor("ADMIN"));
            em.clear();
            guardada = em.find(Solicitud.class, id);
            assertEquals(EstadoSolicitud.CONFIRMADA, guardada.getEstado());
            assertEquals(1L, guardada.getVersion());
            assertEquals(creacion, guardada.getFechaCreacion());
            assertFalse(guardada.getFechaActualizacion().isBefore(creacion));
            service.eliminar(id, actor("ADMIN"));
            assertFalse(solicitudes.existsById(id));
            assertTrue(usuarios.existsById(cliente.getId()));
        } finally {
            em.close();
        }
    }

    @Test
    void dosTransaccionesConLaMismaVersionNoPuedenSobrescribirse() {
        Long id = crearCita();
        EntityManager primera = entityManagerFactory.createEntityManager();
        EntityManager segunda = entityManagerFactory.createEntityManager();
        try {
            primera.getTransaction().begin();
            segunda.getTransaction().begin();
            Solicitud a = primera.find(Solicitud.class, id);
            Solicitud b = segunda.find(Solicitud.class, id);
            assertEquals(a.getVersion(), b.getVersion());
            a.setEstado(EstadoSolicitud.CONFIRMADA);
            primera.getTransaction().commit();
            b.setEstado(EstadoSolicitud.CANCELADA);
            assertThrows(jakarta.persistence.OptimisticLockException.class, segunda::flush);
            segunda.getTransaction().rollback();
            primera.clear();
            assertEquals(EstadoSolicitud.CONFIRMADA, primera.find(Solicitud.class, id).getEstado());
        } finally {
            cerrar(primera);
            cerrar(segunda);
        }
    }

    @Test
    void eliminarConVersionAntiguaNoBorraUnaCitaModificada() {
        Long id = crearCita();
        EntityManager antigua = entityManagerFactory.createEntityManager();
        try {
            antigua.getTransaction().begin();
            Solicitud desactualizada = antigua.find(Solicitud.class, id);
            var cambio = new SolicitudEstadoRequest();
            cambio.setEstado(EstadoSolicitud.CONFIRMADA);
            service.cambiarEstado(id, cambio, actor("ADMIN"));
            antigua.remove(desactualizada);
            assertThrows(jakarta.persistence.OptimisticLockException.class, antigua::flush);
            antigua.getTransaction().rollback();
            assertTrue(solicitudes.existsById(id));
        } finally {
            cerrar(antigua);
        }
    }

    private Long crearCita() {
        var request = new SolicitudRequest();
        request.setMascota("Firulais");
        request.setMotivo("Control anual");
        request.setFechaHora(LocalDateTime.of(2099, 11, 22, 10, 30));
        Long id = service.crear(request, actor("CLIENTE")).getId();
        ids.add(id);
        return id;
    }

    private TestingAuthenticationToken actor(String rol) {
        return new TestingAuthenticationToken(cliente.getId().toString(), null, "ROLE_" + rol);
    }

    private void cerrar(EntityManager em) {
        try {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }
}
