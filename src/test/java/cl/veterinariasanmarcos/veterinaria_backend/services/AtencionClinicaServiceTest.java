package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AtencionClinicaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.LineaClinicaAnulacionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MedicamentoIndicadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.VacunaAdministradaCorrectionRequest;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.model.AtencionClinica;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.MedicamentoIndicado;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.VacunaAdministrada;
import cl.veterinariasanmarcos.veterinaria_backend.repository.AtencionClinicaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MedicamentoIndicadoRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.VacunaAdministradaRepository;

@ExtendWith(MockitoExtension.class)
class AtencionClinicaServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-08T13:00:00Z"), ZoneId.of("America/Santiago"));

    @Mock private AtencionClinicaRepository atenciones;
    @Mock private MedicamentoIndicadoRepository medicamentos;
    @Mock private VacunaAdministradaRepository vacunas;
    @Mock private MascotaRepository mascotas;
    @Mock private SolicitudRepository solicitudes;
    @Mock private UsuarioRepository usuarios;
    @Mock private EntityManager entityManager;

    private AtencionClinicaService service;
    private final Authentication admin = actor("ADMIN", 900L);
    private final Authentication cliente = actor("CLIENTE", 101L);

    @BeforeEach
    void preparar() {
        service = new AtencionClinicaService(atenciones, medicamentos, vacunas, mascotas, solicitudes,
                usuarios, CLOCK);
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }

    @Test
    void registraAtencionSinCitaYConservaDiagnostico() {
        stubAdmin();
        when(mascotas.findByIdForUpdate(10L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        when(atenciones.saveAndFlush(any(AtencionClinica.class))).thenAnswer(invocation -> {
            AtencionClinica atencion = invocation.getArgument(0);
            atencion.setId(40L);
            atencion.setVersion(0L);
            return atencion;
        });

        var response = service.registrar(10L, request(), admin);

        assertEquals(40L, response.getId());
        assertEquals("Diagnóstico", response.getDiagnostico());
        assertNull(response.getSolicitudId());
        verify(solicitudes, never()).findByIdForUpdate(any());
    }

    @Test
    void registraAtencionConSolicitudCompletadaDeLaMismaMascota() {
        stubAdmin();
        Mascota mascota = mascota(10L, 101L, true);
        Solicitud solicitud = solicitud(20L, mascota, EstadoSolicitud.COMPLETADA);
        when(mascotas.findByIdForUpdate(10L)).thenReturn(Optional.of(mascota));
        when(solicitudes.findByIdForUpdate(20L)).thenReturn(Optional.of(solicitud));
        when(atenciones.existsBySolicitudId(20L)).thenReturn(false);
        when(atenciones.saveAndFlush(any(AtencionClinica.class))).thenAnswer(invocation -> {
            AtencionClinica atencion = invocation.getArgument(0);
            atencion.setId(40L);
            atencion.setVersion(0L);
            return atencion;
        });

        var response = service.registrar(10L, requestWithSolicitud(20L), admin);

        assertEquals(20L, response.getSolicitudId());
        verify(mascotas).findByIdForUpdate(10L);
        verify(solicitudes).findByIdForUpdate(20L);
    }

    @Test
    void rechazaSolicitudNoCompletadaYSolicitudDeOtraMascota() {
        stubAdmin();
        Mascota mascota = mascota(10L, 101L, true);
        when(mascotas.findByIdForUpdate(10L)).thenReturn(Optional.of(mascota));
        when(solicitudes.findByIdForUpdate(20L)).thenReturn(Optional.of(solicitud(20L, mascota, EstadoSolicitud.CONFIRMADA)));
        assertType(ApplicationException.Type.CONFLICT,
                () -> service.registrar(10L, requestWithSolicitud(20L), admin));

        Mascota otra = mascota(11L, 101L, true);
        when(solicitudes.findByIdForUpdate(20L)).thenReturn(Optional.of(solicitud(20L, otra, EstadoSolicitud.COMPLETADA)));
        assertType(ApplicationException.Type.CONFLICT,
                () -> service.registrar(10L, requestWithSolicitud(20L), admin));
    }

    @ParameterizedTest
    @CsvSource({
            "uq_atenciones_clinicas_solicitud, true",
            "atenciones_clinicas.uq_atenciones_clinicas_solicitud, true",
            "otra_restriccion, false"
    })
    void traduceSoloLaRestriccionUnicaDeSolicitud(String restriccion, boolean duplicadoDeSolicitud) {
        stubAdmin();
        Mascota mascota = mascota(10L, 101L, true);
        when(mascotas.findByIdForUpdate(10L)).thenReturn(Optional.of(mascota));
        when(solicitudes.findByIdForUpdate(20L))
                .thenReturn(Optional.of(solicitud(20L, mascota, EstadoSolicitud.COMPLETADA)));
        var error = new DataIntegrityViolationException("Restricción de integridad",
                new ConstraintViolationException("Clave duplicada", new SQLException("Clave duplicada", "23000", 1062),
                        restriccion));
        when(atenciones.saveAndFlush(any(AtencionClinica.class))).thenThrow(error);

        if (duplicadoDeSolicitud) {
            assertType(ApplicationException.Type.CONFLICT,
                    () -> service.registrar(10L, requestWithSolicitud(20L), admin));
        } else {
            assertSame(error, assertThrows(DataIntegrityViolationException.class,
                    () -> service.registrar(10L, requestWithSolicitud(20L), admin)));
        }
    }

    @Test
    void rechazaMascotaInactivaParaRegistrarPeroPermiteSuHistorial() {
        stubAdmin();
        Mascota inactiva = mascota(10L, 101L, false);
        when(mascotas.findByIdForUpdate(10L)).thenReturn(Optional.of(inactiva));
        assertType(ApplicationException.Type.CONFLICT, () -> service.registrar(10L, request(), admin));

        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(inactiva));
        when(atenciones.findByMascotaIdOrderByFechaAtencionDescIdDesc(10L)).thenReturn(List.of());
        assertEquals(0, service.listarHistorial(10L, cliente).size());
    }

    @Test
    void clienteNoPuedeEscribirYNoPuedeLeerMascotaAjena() {
        assertStatus(HttpStatus.FORBIDDEN, () -> service.registrar(10L, request(), cliente));
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.empty());
        assertType(ApplicationException.Type.NOT_FOUND, () -> service.listarHistorial(10L, cliente));
    }

    @Test
    void validaFechasYDiagnostico() {
        AtencionClinicaRequest futura = request();
        futura.setFechaAtencion(LocalDateTime.of(2026, 12, 8, 11, 1));
        assertType(ApplicationException.Type.INVALID_INPUT, () -> service.registrar(10L, futura, admin));

        AtencionClinicaRequest sinDiagnostico = request();
        sinDiagnostico.setDiagnostico("  ");
        assertType(ApplicationException.Type.INVALID_INPUT, () -> service.registrar(10L, sinDiagnostico, admin));
    }

    @Test
    void validaVacunaSinProductoComercialYFechasConsistentes() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, true));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        VacunaAdministradaRequest vacuna = vacunaRequest();
        vacuna.setFechaAdministracion(LocalDate.of(2026, 12, 7));
        vacuna.setProximaDosis(LocalDate.of(2026, 12, 6));
        assertType(ApplicationException.Type.INVALID_INPUT,
                () -> service.agregarVacuna(40L, vacuna, admin));

        vacuna.setProximaDosis(LocalDate.of(2027, 12, 7));
        when(vacunas.saveAndFlush(any(VacunaAdministrada.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service.agregarVacuna(40L, vacuna, admin);
        verify(vacunas).saveAndFlush(any(VacunaAdministrada.class));
    }

    @Test
    void actualizacionRechazaVersionObsoleta() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, false));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        AtencionClinicaUpdateRequest update = update(1L);
        assertType(ApplicationException.Type.CONFLICT, () -> service.actualizar(40L, update, admin));
        verify(entityManager, never()).lock(any(AtencionClinica.class), eq(LockModeType.PESSIMISTIC_FORCE_INCREMENT));
    }

    @Test
    void anulaMedicamentoConMotivoYVersion() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, false));
        MedicamentoIndicado medicamento = medicamento(60L, atencion, 0L, true);
        when(medicamentos.findById(60L)).thenReturn(Optional.of(medicamento));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        when(medicamentos.findByIdForUpdate(60L)).thenReturn(Optional.of(medicamento));
        when(medicamentos.saveAndFlush(medicamento)).thenReturn(medicamento);

        LineaClinicaAnulacionRequest request = new LineaClinicaAnulacionRequest();
        request.setVersion(0L);
        request.setMotivoAnulacion("Indicación corregida");
        var response = service.anularMedicamento(40L, 60L, request, admin);

        assertEquals(false, response.isVigente());
        assertEquals("Indicación corregida", response.getMotivoAnulacion());
        verify(atenciones).saveAndFlush(atencion);
        verify(entityManager).lock(atencion, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void corrigeMedicamentoYRechazaSegundoReemplazo() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, false));
        MedicamentoIndicado original = medicamento(60L, atencion, 0L, true);
        when(medicamentos.findById(60L)).thenReturn(Optional.of(original));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        when(medicamentos.findByIdForUpdate(60L)).thenReturn(Optional.of(original));
        when(medicamentos.existsByReferenciaOriginalId(60L)).thenReturn(false);
        when(medicamentos.saveAndFlush(any(MedicamentoIndicado.class))).thenAnswer(invocation -> {
            MedicamentoIndicado medicamento = invocation.getArgument(0);
            if (medicamento.getId() == null) medicamento.setId(61L);
            return medicamento;
        });

        MedicamentoIndicadoCorrectionRequest request = new MedicamentoIndicadoCorrectionRequest();
        request.setVersion(0L);
        request.setMotivoAnulacion("Dosis incorrecta");
        request.setReemplazo(medicamentoRequest());
        var response = service.corregirMedicamento(40L, 60L, request, admin);
        assertEquals(61L, response.getId());
        assertEquals(60L, response.getReferenciaOriginalId());

        original.setVigente(true);
        original.setVersion(0L);
        when(medicamentos.existsByReferenciaOriginalId(60L)).thenReturn(true);
        assertType(ApplicationException.Type.CONFLICT, () -> service.corregirMedicamento(40L, 60L, request, admin));
    }

    @Test
    void listaVacunasPorMascotaOrdenaYPermiteMascotaInactiva() {
        VacunaAdministrada vacuna = new VacunaAdministrada();
        vacuna.setId(70L);
        vacuna.setAtencion(atencion(40L, mascota(10L, 101L, false)));
        vacuna.setNombreHistorico("Vacuna histórica");
        vacuna.setFechaAdministracion(LocalDate.of(2026, 12, 7));
        vacuna.setVigente(true);
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(
                Optional.of(mascota(10L, 101L, false)));
        when(vacunas.findByMascotaIdOrderByFechaAdministracionDescIdDesc(10L))
                .thenReturn(List.of(vacuna));

        var response = service.listarVacunas(10L, cliente);

        assertEquals(1, response.size());
        assertEquals(70L, response.get(0).getId());
        verify(vacunas).findByMascotaIdOrderByFechaAdministracionDescIdDesc(10L);
    }

    @Test
    void rechazaLineaNulaEnColeccionDeRegistro() {
        stubAdmin();
        when(mascotas.findByIdForUpdate(10L)).thenReturn(
                Optional.of(mascota(10L, 101L, true)));
        AtencionClinicaRequest request = request();
        request.setMedicamentos(java.util.Arrays.asList((MedicamentoIndicadoRequest) null));

        assertType(ApplicationException.Type.INVALID_INPUT,
                () -> service.registrar(10L, request, admin));
    }

    @Test
    void rechazaCorreccionCruzadaEntreAtenciones() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, false));
        AtencionClinica otraAtencion = atencion(41L, mascota(11L, 101L, false));
        MedicamentoIndicado original = medicamento(60L, atencion, 0L, true);
        MedicamentoIndicado bloqueado = medicamento(60L, otraAtencion, 0L, true);
        when(medicamentos.findById(60L)).thenReturn(Optional.of(original));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        when(medicamentos.findByIdForUpdate(60L)).thenReturn(Optional.of(bloqueado));

        MedicamentoIndicadoCorrectionRequest request = new MedicamentoIndicadoCorrectionRequest();
        request.setVersion(0L);
        request.setMotivoAnulacion("Corrección clínica");
        request.setReemplazo(medicamentoRequest());

        assertType(ApplicationException.Type.CONFLICT,
                () -> service.corregirMedicamento(40L, 60L, request, admin));
    }

    @Test
    void versionCeroEsValidaParaAnulacion() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, false));
        MedicamentoIndicado medicamento = medicamento(60L, atencion, 0L, true);
        when(medicamentos.findById(60L)).thenReturn(Optional.of(medicamento));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        when(medicamentos.findByIdForUpdate(60L)).thenReturn(Optional.of(medicamento));
        when(medicamentos.saveAndFlush(medicamento)).thenReturn(medicamento);
        LineaClinicaAnulacionRequest request = new LineaClinicaAnulacionRequest();
        request.setVersion(0L);
        request.setMotivoAnulacion("Anulación válida");

        var response = service.anularMedicamento(40L, 60L, request, admin);

        assertEquals(false, response.isVigente());
    }

    @Test
    void corrigeVacunaConservaOriginalYFuerzaIncremento() {
        stubAdmin();
        AtencionClinica atencion = atencion(40L, mascota(10L, 101L, false));
        VacunaAdministrada original = vacuna(70L, atencion, 0L, true);
        when(vacunas.findById(70L)).thenReturn(Optional.of(original));
        when(atenciones.findByIdForUpdate(40L)).thenReturn(Optional.of(atencion));
        when(vacunas.findByIdForUpdate(70L)).thenReturn(Optional.of(original));
        when(vacunas.existsByReferenciaOriginalId(70L)).thenReturn(false);
        when(vacunas.saveAndFlush(any(VacunaAdministrada.class))).thenAnswer(invocation -> {
            VacunaAdministrada guardada = invocation.getArgument(0);
            if (guardada.getId() == null) {
                guardada.setId(71L);
            }
            return guardada;
        });

        VacunaAdministradaCorrectionRequest request = new VacunaAdministradaCorrectionRequest();
        request.setVersion(0L);
        request.setMotivoAnulacion("Lote corregido");
        request.setReemplazo(vacunaRequest());

        var response = service.corregirVacuna(40L, 70L, request, admin);

        assertEquals(71L, response.getId());
        assertEquals(70L, response.getReferenciaOriginalId());
        assertEquals("Vacuna histÃ³rica", original.getNombreHistorico());
        assertEquals(false, original.isVigente());
        verify(entityManager).lock(atencion, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    }

    private VacunaAdministrada vacuna(Long id, AtencionClinica atencion, Long version, boolean vigente) {
        VacunaAdministrada vacuna = new VacunaAdministrada();
        vacuna.setId(id);
        vacuna.setAtencion(atencion);
        vacuna.setNombreHistorico("Vacuna histÃ³rica");
        vacuna.setFechaAdministracion(LocalDate.of(2026, 12, 7));
        vacuna.setVersion(version);
        vacuna.setVigente(vigente);
        return vacuna;
    }

    private AtencionClinicaRequest request() {
        AtencionClinicaRequest request = new AtencionClinicaRequest();
        request.setFechaAtencion(LocalDateTime.of(2026, 12, 7, 10, 0));
        request.setMotivoConsulta("Control");
        request.setDiagnostico("Diagnóstico");
        request.setTratamiento(null);
        return request;
    }

    private AtencionClinicaRequest requestWithSolicitud(Long id) {
        AtencionClinicaRequest request = request();
        request.setSolicitudId(id);
        return request;
    }

    private AtencionClinicaUpdateRequest update(Long version) {
        AtencionClinicaUpdateRequest request = new AtencionClinicaUpdateRequest();
        request.setVersion(version);
        request.setFechaAtencion(LocalDateTime.of(2026, 12, 7, 10, 0));
        request.setMotivoConsulta("Control");
        request.setDiagnostico("Actualizado");
        return request;
    }

    private MedicamentoIndicadoRequest medicamentoRequest() {
        MedicamentoIndicadoRequest request = new MedicamentoIndicadoRequest();
        request.setNombreHistorico("Medicamento histórico");
        request.setDosis("10 mg");
        return request;
    }

    private VacunaAdministradaRequest vacunaRequest() {
        VacunaAdministradaRequest request = new VacunaAdministradaRequest();
        request.setNombreHistorico("Vacuna histórica");
        request.setFechaAdministracion(LocalDate.of(2026, 12, 7));
        return request;
    }

    private AtencionClinica atencion(Long id, Mascota mascota) {
        AtencionClinica atencion = new AtencionClinica();
        atencion.setId(id);
        atencion.setMascota(mascota);
        atencion.setFechaAtencion(LocalDateTime.of(2026, 12, 7, 10, 0));
        atencion.setMotivoConsulta("Control");
        atencion.setDiagnostico("Diagnóstico");
        atencion.setVersion(0L);
        return atencion;
    }

    private MedicamentoIndicado medicamento(Long id, AtencionClinica atencion, Long version, boolean vigente) {
        MedicamentoIndicado medicamento = new MedicamentoIndicado();
        medicamento.setId(id);
        medicamento.setAtencion(atencion);
        medicamento.setNombreHistorico("Medicamento histórico");
        medicamento.setVersion(version);
        medicamento.setVigente(vigente);
        return medicamento;
    }

    private Solicitud solicitud(Long id, Mascota mascota, EstadoSolicitud estado) {
        Solicitud solicitud = new Solicitud();
        solicitud.setId(id);
        solicitud.setMascotaRelacionada(mascota);
        solicitud.setEstado(estado);
        return solicitud;
    }

    private Mascota mascota(Long id, Long propietarioId, boolean activo) {
        Mascota mascota = new Mascota();
        mascota.setId(id);
        mascota.setPropietario(usuario(propietarioId, "CLIENTE", true));
        mascota.setActivo(activo);
        mascota.setNombre("Firulais");
        return mascota;
    }

    private Usuario usuario(Long id, String rol, boolean activo) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        usuario.setActivo(activo);
        usuario.setNombre("Cuenta " + id);
        return usuario;
    }

    private Authentication actor(String rol, Long id) {
        return new TestingAuthenticationToken(id.toString(), null, "ROLE_" + rol);
    }

    private void stubAdmin() {
        when(usuarios.findById(900L)).thenReturn(Optional.of(usuario(900L, "ADMIN", true)));
    }

    private void assertType(ApplicationException.Type type, org.junit.jupiter.api.function.Executable action) {
        assertEquals(type, assertThrows(ApplicationException.class, action).getType());
    }

    private void assertStatus(HttpStatus status, org.junit.jupiter.api.function.Executable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action).getStatusCode());
    }
}
