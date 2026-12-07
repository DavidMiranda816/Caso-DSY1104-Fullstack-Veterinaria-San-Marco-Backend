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
import org.springframework.test.context.ContextConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieServicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.CategoriaServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieMascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

/**
 * No ejecutar hasta autorizar una instancia MySQL local dedicada en el puerto 3307,
 * con el esquema V1-V12 preparado y una cuenta limitada a solicitudes_api_test.
 * No toma DB_URL/DB_USERNAME/DB_PASSWORD ni importa application.properties.
 * Flyway permanece desactivado y Hibernate solo valida el esquema.
 */
@EnabledIfSystemProperty(named = "solicitudes.integration.enabled", matches = "true")
@ContextConfiguration(initializers = LocalMySqlIntegrationSafety.class)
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
    @Import({SolicitudService.class, SolicitudMapper.class, DisponibilidadService.class,
            ServicioCompatibilidadService.class, AgendaBloqueoService.class,
            AgendaOcupacionService.class})
    static class Config { }

    @Autowired private SolicitudService service;
    @Autowired private SolicitudRepository solicitudes;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private MascotaRepository mascotas;
    @Autowired private ServicioRepository servicios;
    @Autowired private EspecieMascotaRepository especiesMascota;
    @Autowired private EspecieServicioRepository especiesServicio;
    @Autowired private CategoriaServicioRepository categoriasServicio;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private PlatformTransactionManager transactionManager;
    private final List<Long> ids = new ArrayList<>();
    private Usuario cliente;
    private Mascota mascota;
    private Servicio servicio;

    @BeforeEach
    void crearClienteDePrueba() {
        cliente = usuarios.saveAndFlush(Usuario.builder().nombre("Cliente de prueba")
                .correo(UUID.randomUUID() + "@ejemplo.cl").passwordHash("hash-solo-pruebas")
                .rol("CLIENTE").activo(true).fechaCreacion(LocalDateTime.now()).build());
        EspecieMascota especieMascota = especiesMascota.findByCodigo("PERRO").orElseThrow();
        mascota = new Mascota();
        mascota.setPropietario(cliente);
        mascota.setNombre("Firulais");
        mascota.setEspecie(especieMascota);
        mascota.setSexo(SexoMascota.MACHO);
        mascota.setActivo(true);
        mascota = mascotas.saveAndFlush(mascota);
        EspecieServicio especieServicio = especiesServicio.findByNombreIn(List.of("Perro / Gato")).stream()
                .findFirst().orElseThrow();
        servicio = servicios.saveAndFlush(Servicio.builder().codigo("IT" + UUID.randomUUID().toString().replace("-", "").substring(0, 8))
                .nombre("Consulta integración").categoria(categoriasServicio.findByNombre("Consultas").orElseThrow())
                .especies(new java.util.LinkedHashSet<>(List.of(especieServicio)))
                .duracionMinutos(30).precio(new java.math.BigDecimal("15000"))
                .activo(true).requiereCoordinacion(false).build());
    }

    @AfterEach
    void limpiarSoloDatosDeEstaPrueba() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            solicitudes.deleteAllById(ids);
            solicitudes.flush();
            if (mascota != null) {
                mascotas.deleteById(mascota.getId());
            }
            if (servicio != null) {
                servicios.deleteById(servicio.getId());
            }
            if (cliente != null) {
                usuarios.deleteById(cliente.getId());
            }
        });
    }

    @Test
    void persisteRelacionFechasEstadoVersionYCancelaSinBorrarUsuario() {
        Long id = crearCita();
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            Solicitud guardada = em.find(Solicitud.class, id);
            assertEquals(cliente.getId(), guardada.getCliente().getId());
            assertEquals("Firulais", guardada.getMascota());
            assertEquals(mascota.getId(), guardada.getMascotaRelacionada().getId());
            assertEquals(servicio.getId(), guardada.getServicio().getId());
            assertEquals("Consulta integración", guardada.getServicioNombreHistorico());
            assertEquals(new java.math.BigDecimal("15000.00"), guardada.getPrecioHistorico());
            assertEquals(30, guardada.getDuracionReservadaMinutos());
            assertEquals(LocalDateTime.of(2099, 11, 23, 11, 0), guardada.getFechaHoraFin());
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
            em.clear();
            Solicitud cancelada = em.find(Solicitud.class, id);
            assertNotNull(cancelada);
            assertEquals(EstadoSolicitud.CANCELADA, cancelada.getEstado());
            assertEquals("Firulais", cancelada.getMascota());
            assertEquals("Consulta integración", cancelada.getServicioNombreHistorico());
            long versionCancelada = cancelada.getVersion();
            service.eliminar(id, actor("ADMIN"));
            em.clear();
            Solicitud canceladaRepetida = em.find(Solicitud.class, id);
            assertEquals(EstadoSolicitud.CANCELADA, canceladaRepetida.getEstado());
            assertEquals(versionCancelada, canceladaRepetida.getVersion());
            assertEquals(id, service.obtenerPorId(id, actor("ADMIN")).getId());
            assertEquals(EstadoSolicitud.CANCELADA, service.obtenerPorId(id, actor("ADMIN")).getEstado());
            Long nuevaId = crearCita();
            assertNotEquals(id, nuevaId);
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
    void cancelarConVersionAntiguaNoModificaUnaCitaModificada() {
        Long id = crearCita();
        EntityManager antigua = entityManagerFactory.createEntityManager();
        try {
            antigua.getTransaction().begin();
            Solicitud desactualizada = antigua.find(Solicitud.class, id);
            var cambio = new SolicitudEstadoRequest();
            cambio.setEstado(EstadoSolicitud.CONFIRMADA);
            service.cambiarEstado(id, cambio, actor("ADMIN"));
            desactualizada.setEstado(EstadoSolicitud.CANCELADA);
            assertThrows(jakarta.persistence.OptimisticLockException.class, antigua::flush);
            antigua.getTransaction().rollback();
            assertEquals(EstadoSolicitud.CONFIRMADA, solicitudes.findById(id).orElseThrow().getEstado());
        } finally {
            cerrar(antigua);
        }
    }

    private Long crearCita() {
        var request = new SolicitudRequest();
        request.setMascotaId(mascota.getId());
        request.setServicioId(servicio.getId());
        request.setMotivo("Control anual");
        request.setFechaHora(LocalDateTime.of(2099, 11, 23, 10, 30));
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
