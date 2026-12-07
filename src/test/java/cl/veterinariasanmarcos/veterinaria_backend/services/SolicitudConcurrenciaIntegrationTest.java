package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieServicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.CategoriaServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieMascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

/**
 * Pruebas de concurrencia real contra una instancia MySQL dedicada.
 * Permanecen deshabilitadas salvo autorizacion explicita mediante propiedad.
 */
@EnabledIfSystemProperty(named = "solicitudes.concurrency.integration.enabled", matches = "true")
@ContextConfiguration(initializers = LocalMySqlIntegrationSafety.class)
@SpringBootTest(classes = SolicitudPersistenciaIntegrationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "spring.config.location=optional:classpath:/solicitudes-integration-isolated.properties",
            "spring.datasource.url=jdbc:mysql://127.0.0.1:3307/solicitudes_api_test?allowPublicKeyRetrieval=true&useSSL=false",
            "spring.datasource.username=solicitudes_test",
            "spring.datasource.password=${SOLICITUDES_TEST_DB_PASSWORD:}",
            "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false"
        })
class SolicitudConcurrenciaIntegrationTest {
    @Autowired private SolicitudService service;
    @Autowired private SolicitudRepository solicitudes;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private MascotaRepository mascotas;
    @Autowired private ServicioRepository servicios;
    @Autowired private EspecieMascotaRepository especiesMascota;
    @Autowired private EspecieServicioRepository especiesServicio;
    @Autowired private CategoriaServicioRepository categoriasServicio;

    private Usuario cliente;
    private Mascota mascota;
    private Servicio servicio;

    @BeforeEach
    void prepararFixtures() {
        cliente = usuarios.saveAndFlush(Usuario.builder().nombre("Cliente concurrencia")
                .correo(UUID.randomUUID() + "@ejemplo.cl").passwordHash("hash-solo-pruebas")
                .rol("CLIENTE").activo(true).fechaCreacion(LocalDateTime.now()).build());
        EspecieMascota especieMascota = especiesMascota.findByCodigo("PERRO").orElseThrow();
        mascota = new Mascota();
        mascota.setPropietario(cliente);
        mascota.setNombre("Firulais concurrencia");
        mascota.setEspecie(especieMascota);
        mascota.setSexo(SexoMascota.MACHO);
        mascota.setActivo(true);
        mascota = mascotas.saveAndFlush(mascota);
        EspecieServicio especieServicio = especiesServicio.findByNombreIn(List.of("Perro / Gato"))
                .stream().findFirst().orElseThrow();
        servicio = servicios.saveAndFlush(Servicio.builder()
                .codigo("CT" + UUID.randomUUID().toString().replace("-", "").substring(0, 8))
                .nombre("Consulta concurrencia")
                .categoria(categoriasServicio.findByNombre("Consultas").orElseThrow())
                .especies(new java.util.LinkedHashSet<>(List.of(especieServicio)))
                .duracionMinutos(30).precio(new BigDecimal("15000"))
                .activo(true).requiereCoordinacion(false).build());
    }

    @AfterEach
    void limpiarFixtures() {
        solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(cliente.getId())
                .forEach(solicitud -> solicitudes.deleteById(solicitud.getId()));
        solicitudes.flush();
        mascotas.deleteById(mascota.getId());
        servicios.deleteById(servicio.getId());
        usuarios.deleteById(cliente.getId());
    }

    @Test
    void dosReservasMismoHorarioSoloPermitenUna() throws Exception {
        ejecutarConcurrentemente(request(LocalDateTime.of(2099, 11, 23, 10, 30)),
                request(LocalDateTime.of(2099, 11, 23, 10, 30)));
    }

    @Test
    void dosReservasParcialmenteSuperpuestasSoloPermitenUna() throws Exception {
        ejecutarConcurrentemente(request(LocalDateTime.of(2099, 11, 23, 10, 30)),
                request(LocalDateTime.of(2099, 11, 23, 10, 45)));
    }

    @Test
    void cancelacionYReservaConcurrentesConservanUnaSolaOcupacionActiva() throws Exception {
        Long originalId = service.crear(request(LocalDateTime.of(2099, 11, 23, 10, 30)), actor()).getId();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try {
            Future<Boolean> cancelacion = executor.submit(() -> intentarCancelar(originalId, inicio));
            Future<Boolean> reserva = executor.submit(() -> intentarReservar(request(LocalDateTime.of(2099, 11, 23, 10, 30)), inicio));
            inicio.countDown();
            assertTrue(cancelacion.get(10, TimeUnit.SECONDS));
            boolean reservaExitosa = reserva.get(10, TimeUnit.SECONDS);

            List<cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud> citas =
                    solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(cliente.getId());
            assertEquals(cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.CANCELADA,
                    solicitudes.findById(originalId).orElseThrow().getEstado());
            assertEquals(reservaExitosa ? 2 : 1, citas.size());
            assertEquals(1, citas.stream().filter(cita -> cita.getEstado() != cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.CANCELADA).count());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    void dosCancelacionesConcurrentesConservanLaMismaFilaCancelada() throws Exception {
        Long id = service.crear(request(LocalDateTime.of(2099, 11, 23, 10, 30)), actor()).getId();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try {
            Future<Boolean> primera = executor.submit(() -> intentarCancelar(id, inicio));
            Future<Boolean> segunda = executor.submit(() -> intentarCancelar(id, inicio));
            inicio.countDown();
            assertTrue(primera.get(10, TimeUnit.SECONDS));
            assertTrue(segunda.get(10, TimeUnit.SECONDS));
            assertEquals(cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.CANCELADA,
                    solicitudes.findById(id).orElseThrow().getEstado());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private void ejecutarConcurrentemente(SolicitudRequest primera, SolicitudRequest segunda) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try {
            Future<Boolean> resultadoA = executor.submit(() -> intentar(primera, inicio));
            Future<Boolean> resultadoB = executor.submit(() -> intentar(segunda, inicio));
            inicio.countDown();
            int exitos = (resultadoA.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (resultadoB.get(10, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, exitos);
            assertEquals(1, solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(cliente.getId()).size());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private boolean intentar(SolicitudRequest request, CountDownLatch inicio) throws InterruptedException {
        inicio.await(10, TimeUnit.SECONDS);
        try {
            service.crear(request, actor());
            return true;
        } catch (ResponseStatusException exception) {
            assertEquals(409, exception.getStatusCode().value());
            return false;
        }
    }

    private boolean intentarReservar(SolicitudRequest request, CountDownLatch inicio) throws InterruptedException {
        inicio.await(10, TimeUnit.SECONDS);
        try {
            service.crear(request, actor());
            return true;
        } catch (ResponseStatusException exception) {
            assertEquals(409, exception.getStatusCode().value());
            return false;
        }
    }

    private boolean intentarCancelar(Long id, CountDownLatch inicio) throws InterruptedException {
        inicio.await(10, TimeUnit.SECONDS);
        service.eliminar(id, new TestingAuthenticationToken("999", null, "ROLE_ADMIN"));
        return true;
    }

    private SolicitudRequest request(LocalDateTime fechaHora) {
        SolicitudRequest request = new SolicitudRequest();
        request.setMascotaId(mascota.getId());
        request.setServicioId(servicio.getId());
        request.setFechaHora(fechaHora);
        request.setMotivo("Prueba de concurrencia");
        return request;
    }

    private TestingAuthenticationToken actor() {
        return new TestingAuthenticationToken(cliente.getId().toString(), null, "ROLE_CLIENTE");
    }
}
