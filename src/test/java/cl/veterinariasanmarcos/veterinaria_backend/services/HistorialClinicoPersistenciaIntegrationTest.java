package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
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
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.model.AtencionClinica;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.MedicamentoIndicado;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.VacunaAdministrada;
import cl.veterinariasanmarcos.veterinaria_backend.repository.AtencionClinicaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.CategoriaServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieMascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MedicamentoIndicadoRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.VacunaAdministradaRepository;

/**
 * Pruebas reales del modelo clínico. Permanecen deshabilitadas hasta autorizar
 * una instancia MySQL local dedicada en 127.0.0.1:3307.
 */
@EnabledIfSystemProperty(named = "historial.clinico.integration.enabled", matches = "true")
@ContextConfiguration(initializers = LocalMySqlIntegrationSafety.class)
@SpringBootTest(classes = HistorialClinicoPersistenciaIntegrationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
            "spring.config.location=optional:classpath:/historial-clinico-integration-isolated.properties",
            "spring.datasource.url=jdbc:mysql://127.0.0.1:3307/solicitudes_api_test?allowPublicKeyRetrieval=true&useSSL=false",
            "spring.datasource.username=solicitudes_test",
            "spring.datasource.password=${SOLICITUDES_TEST_DB_PASSWORD:}",
            "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false"
        })
class HistorialClinicoPersistenciaIntegrationTest {

    private static final ZoneId ZONA = ZoneId.of("America/Santiago");

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = AtencionClinica.class)
    @EnableJpaRepositories(basePackageClasses = AtencionClinicaRepository.class)
    static class Config {
        @Bean
        AtencionClinicaService atencionClinicaService(AtencionClinicaRepository atenciones,
                MedicamentoIndicadoRepository medicamentos, VacunaAdministradaRepository vacunas,
                MascotaRepository mascotas, SolicitudRepository solicitudes, UsuarioRepository usuarios) {
            return new AtencionClinicaService(atenciones, medicamentos, vacunas, mascotas, solicitudes, usuarios);
        }
    }

    @Autowired private AtencionClinicaService service;
    @Autowired private AtencionClinicaRepository atenciones;
    @Autowired private MedicamentoIndicadoRepository medicamentos;
    @Autowired private VacunaAdministradaRepository vacunas;
    @Autowired private MascotaRepository mascotas;
    @Autowired private SolicitudRepository solicitudes;
    @Autowired private ServicioRepository servicios;
    @Autowired private CategoriaServicioRepository categorias;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private EspecieMascotaRepository especiesMascota;
    @Autowired private PlatformTransactionManager transactionManager;

    private Usuario cliente;
    private Usuario admin;
    private Mascota mascota;
    private Servicio servicio;

    @BeforeEach
    void preparar() {
        cliente = usuarios.saveAndFlush(usuario("CLIENTE"));
        admin = usuarios.saveAndFlush(usuario("ADMIN"));
        EspecieMascota especie = especiesMascota.findByCodigo("PERRO").orElseThrow();
        mascota = new Mascota();
        mascota.setPropietario(cliente);
        mascota.setNombre("Paciente integración");
        mascota.setEspecie(especie);
        mascota.setActivo(true);
        mascota = mascotas.saveAndFlush(mascota);
        servicio = servicios.saveAndFlush(Servicio.builder()
                .codigo("IT" + UUID.randomUUID().toString().substring(0, 8))
                .nombre("Consulta de integración clínica")
                .categoria(categorias.findByNombre("Consultas").orElseThrow())
                .duracionMinutos(30)
                .precio(new BigDecimal("15000.00"))
                .build());
    }

    @AfterEach
    void limpiar() {
        if (mascota != null && mascota.getId() != null) {
            List<AtencionClinica> atencionesMascota =
                    atenciones.findByMascotaIdOrderByFechaAtencionDescIdDesc(mascota.getId());
            for (AtencionClinica atencion : atencionesMascota) {
                // Cada corrección recibe su ID después del de la línea que reemplaza.
                medicamentos.deleteAll(medicamentos.findByAtencionIdOrderByIdAsc(atencion.getId()).stream()
                        .sorted(Comparator.comparing(MedicamentoIndicado::getId).reversed())
                        .toList());
                vacunas.deleteAll(vacunas.findByAtencionIdOrderByFechaAdministracionDescIdDesc(atencion.getId()).stream()
                        .sorted(Comparator.comparing(VacunaAdministrada::getId).reversed())
                        .toList());
            }
            atenciones.deleteAll(atencionesMascota);
        }
        if (cliente != null) {
            solicitudes.deleteAll(solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(cliente.getId()));
        }
        if (mascota != null && mascota.getId() != null) {
            mascotas.deleteById(mascota.getId());
        }
        if (servicio != null) {
            servicios.deleteById(servicio.getId());
        }
        if (cliente != null) {
            usuarios.deleteById(cliente.getId());
        }
        if (admin != null) {
            usuarios.deleteById(admin.getId());
        }
    }

    @Test
    void persisteAtencionSinCitaMedicamentosYVacunas() {
        AtencionClinicaRequest request = request();
        request.setMedicamentos(List.of(medicamentoRequest()));
        request.setVacunas(List.of(vacunaRequest()));

        AtencionClinicaResponse response = service.registrar(mascota.getId(), request, autenticacionAdmin());

        assertNotNull(response.getId());
        assertTrue(response.getMedicamentos().stream().anyMatch(linea -> linea.isVigente()));
        assertTrue(response.getVacunas().stream().anyMatch(linea -> linea.isVigente()));
        assertTrue(atenciones.findById(response.getId()).isPresent());
    }

    @Test
    void persisteAtencionConSolicitudCompletada() {
        Solicitud solicitud = solicitud(EstadoSolicitud.COMPLETADA, mascota);
        solicitud = solicitudes.saveAndFlush(solicitud);

        AtencionClinicaResponse response = service.registrar(mascota.getId(),
                requestConSolicitud(solicitud.getId()), autenticacionAdmin());

        assertEquals(solicitud.getId(), response.getSolicitudId());
        assertEquals(response.getId(), atenciones.findBySolicitudId(solicitud.getId()).orElseThrow().getId());
    }

    @Test
    void rechazaAtencionDuplicadaParaSolicitud() {
        Solicitud solicitud = solicitudes.saveAndFlush(solicitud(EstadoSolicitud.COMPLETADA, mascota));
        service.registrar(mascota.getId(), requestConSolicitud(solicitud.getId()), autenticacionAdmin());

        assertApplicationConflict(() -> service.registrar(mascota.getId(),
                requestConSolicitud(solicitud.getId()), autenticacionAdmin()));
    }

    @Test
    void rechazaSolicitudHistoricaSinMascotaAsociada() {
        Solicitud historica = solicitudes.saveAndFlush(solicitud(EstadoSolicitud.COMPLETADA, null));

        assertApplicationConflict(() -> service.registrar(mascota.getId(),
                requestConSolicitud(historica.getId()), autenticacionAdmin()));
    }

    @Test
    void conservaOriginalAlCorregirMedicamento() {
        AtencionClinicaResponse atencion = service.registrar(mascota.getId(), request(), autenticacionAdmin());
        MedicamentoIndicadoRequest medicamento = medicamentoRequest();
        var agregado = service.agregarMedicamento(atencion.getId(), medicamento, autenticacionAdmin());

        MedicamentoIndicadoCorrectionRequest correccion = new MedicamentoIndicadoCorrectionRequest();
        correccion.setVersion(agregado.getVersion());
        correccion.setMotivoAnulacion("Indicación corregida");
        correccion.setReemplazo(medicamentoRequest());

        var reemplazo = service.corregirMedicamento(atencion.getId(), agregado.getId(), correccion,
                autenticacionAdmin());

        assertEquals(agregado.getId(), reemplazo.getReferenciaOriginalId());
        assertFalse(medicamentos.findById(agregado.getId()).orElseThrow().isVigente());
        assertTrue(medicamentos.findById(reemplazo.getId()).isPresent());
    }

    @Test
    void rechazaReemplazoCruzadoEntreAtenciones() {
        AtencionClinicaResponse primera = service.registrar(mascota.getId(), request(), autenticacionAdmin());
        AtencionClinicaResponse segunda = service.registrar(mascota.getId(), request(), autenticacionAdmin());
        var medicamento = service.agregarMedicamento(primera.getId(), medicamentoRequest(), autenticacionAdmin());

        var anulacion = new cl.veterinariasanmarcos.veterinaria_backend.dto.LineaClinicaAnulacionRequest();
        anulacion.setVersion(medicamento.getVersion());
        anulacion.setMotivoAnulacion("Referencia cruzada");

        assertApplicationConflict(() -> service.anularMedicamento(segunda.getId(), medicamento.getId(),
                anulacion, autenticacionAdmin()));
    }

    @Test
    void incrementaVersionEfectivamenteYRechazaVersionObsoleta() {
        AtencionClinicaResponse creada = service.registrar(mascota.getId(), request(), autenticacionAdmin());
        Long versionInicial = atenciones.findById(creada.getId()).orElseThrow().getVersion();
        AtencionClinicaUpdateRequest update = update(versionInicial);

        service.actualizar(creada.getId(), update, autenticacionAdmin());
        Long versionActual = atenciones.findById(creada.getId()).orElseThrow().getVersion();

        assertTrue(versionActual > versionInicial);
        assertApplicationConflict(() -> service.actualizar(creada.getId(), update, autenticacionAdmin()));
    }

    @Test
    void rollbackNoConservaAtencionNiLineas() {
        java.util.concurrent.atomic.AtomicReference<Long> id = new java.util.concurrent.atomic.AtomicReference<>();
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);

        assertThrows(IllegalStateException.class, () -> transactions.executeWithoutResult(status -> {
            AtencionClinicaResponse response = service.registrar(mascota.getId(), request(), autenticacionAdmin());
            id.set(response.getId());
            throw new IllegalStateException("rollback de prueba");
        }));

        assertTrue(id.get() != null);
        assertTrue(atenciones.findById(id.get()).isEmpty());
    }

    @Test
    void respetaPropiedadYMascotaInactiva() {
        Usuario otroCliente = usuarios.saveAndFlush(usuario("CLIENTE"));
        Mascota otraMascota = mascotaDe(otroCliente, "Paciente ajeno");

        assertApplicationNotFound(() -> service.listarHistorial(otraMascota.getId(),
                new TestingAuthenticationToken(cliente.getId().toString(), null, "ROLE_CLIENTE")));

        mascota.setActivo(false);
        mascotas.saveAndFlush(mascota);
        assertApplicationConflict(() -> service.registrar(mascota.getId(), request(), autenticacionAdmin()));
        mascotas.deleteById(otraMascota.getId());
        usuarios.deleteById(otroCliente.getId());
    }

    @Test
    void restringeEliminacionFisicaPorClavesForaneas() {
        AtencionClinicaResponse atencion = service.registrar(mascota.getId(), request(), autenticacionAdmin());

        assertThrows(DataIntegrityViolationException.class, () -> mascotas.deleteById(mascota.getId()));
        assertTrue(atenciones.findById(atencion.getId()).isPresent());
    }

    @Test
    void dosTransaccionesNoCreanDosAtencionesParaLaMismaSolicitud() throws Exception {
        Solicitud solicitud = solicitudes.saveAndFlush(solicitud(EstadoSolicitud.COMPLETADA, mascota));
        CountDownLatch listas = new CountDownLatch(2);
        CountDownLatch inicio = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Callable<Boolean> reserva = () -> {
            listas.countDown();
            inicio.await(10, TimeUnit.SECONDS);
            try {
                service.registrar(mascota.getId(), requestConSolicitud(solicitud.getId()), autenticacionAdmin());
                return true;
            } catch (ApplicationException exception) {
                assertEquals(ApplicationException.Type.CONFLICT, exception.getType());
                return false;
            }
        };

        try {
            Future<Boolean> primera = executor.submit(reserva);
            Future<Boolean> segunda = executor.submit(reserva);
            assertTrue(listas.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            assertTrue(primera.get(30, TimeUnit.SECONDS) ^ segunda.get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private AtencionClinicaRequest request() {
        AtencionClinicaRequest request = new AtencionClinicaRequest();
        request.setFechaAtencion(LocalDateTime.now(ZONA).minusHours(1));
        request.setMotivoConsulta("Control preventivo");
        request.setDiagnostico("Diagnóstico de integración");
        return request;
    }

    private AtencionClinicaRequest requestConSolicitud(Long solicitudId) {
        AtencionClinicaRequest request = request();
        request.setSolicitudId(solicitudId);
        return request;
    }

    private AtencionClinicaUpdateRequest update(Long version) {
        AtencionClinicaUpdateRequest update = new AtencionClinicaUpdateRequest();
        update.setVersion(version);
        update.setFechaAtencion(LocalDateTime.now(ZONA).minusHours(1));
        update.setMotivoConsulta("Control actualizado");
        update.setDiagnostico("Diagnóstico actualizado");
        return update;
    }

    private MedicamentoIndicadoRequest medicamentoRequest() {
        MedicamentoIndicadoRequest request = new MedicamentoIndicadoRequest();
        request.setNombreHistorico("Medicamento de integración");
        request.setDosis("10 mg");
        return request;
    }

    private VacunaAdministradaRequest vacunaRequest() {
        VacunaAdministradaRequest request = new VacunaAdministradaRequest();
        request.setNombreHistorico("Vacuna de integración");
        request.setFechaAdministracion(LocalDate.now(ZONA).minusDays(1));
        request.setProximaDosis(LocalDate.now(ZONA).plusMonths(6));
        return request;
    }

    private Solicitud solicitud(EstadoSolicitud estado, Mascota mascotaRelacionada) {
        Solicitud solicitud = new Solicitud();
        solicitud.setCliente(cliente);
        solicitud.setMascota(mascotaRelacionada == null ? "Paciente histórico" : mascotaRelacionada.getNombre());
        solicitud.setMascotaRelacionada(mascotaRelacionada);
        solicitud.setFechaHora(LocalDateTime.now(ZONA).minusDays(1));
        if (mascotaRelacionada != null) {
            solicitud.setServicio(servicio);
            solicitud.setDuracionReservadaMinutos(servicio.getDuracionMinutos());
            solicitud.setFechaHoraFin(solicitud.getFechaHora().plusMinutes(servicio.getDuracionMinutos()));
            solicitud.setPrecioHistorico(servicio.getPrecio());
            solicitud.setServicioNombreHistorico(servicio.getNombre());
        }
        solicitud.setMotivo("Solicitud de integración");
        solicitud.setEstado(estado);
        return solicitud;
    }

    private Mascota mascotaDe(Usuario propietario, String nombre) {
        EspecieMascota especie = especiesMascota.findByCodigo("PERRO").orElseThrow();
        Mascota otra = new Mascota();
        otra.setPropietario(propietario);
        otra.setNombre(nombre);
        otra.setEspecie(especie);
        otra.setActivo(true);
        return mascotas.saveAndFlush(otra);
    }

    private Usuario usuario(String rol) {
        return Usuario.builder()
                .nombre("Usuario integración")
                .correo(UUID.randomUUID() + "@integracion.local")
                .passwordHash("hash-solo-pruebas")
                .rol(rol)
                .activo(true)
                .fechaCreacion(LocalDateTime.now())
                .build();
    }

    private Authentication autenticacionAdmin() {
        return new TestingAuthenticationToken(admin.getId().toString(), null, "ROLE_ADMIN");
    }

    private void assertApplicationConflict(org.junit.jupiter.api.function.Executable executable) {
        assertEquals(ApplicationException.Type.CONFLICT,
                assertThrows(ApplicationException.class, executable).getType());
    }

    private void assertApplicationNotFound(org.junit.jupiter.api.function.Executable executable) {
        assertEquals(ApplicationException.Type.NOT_FOUND,
                assertThrows(ApplicationException.class, executable).getType());
    }
}
