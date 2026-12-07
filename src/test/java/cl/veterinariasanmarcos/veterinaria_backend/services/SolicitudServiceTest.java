package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;

@ExtendWith(MockitoExtension.class)
class SolicitudServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T13:00:00Z"), ZoneId.of("America/Santiago"));
    @Mock private SolicitudRepository solicitudes;
    @Mock private UsuarioRepository usuarios;
    @Mock private MascotaRepository mascotas;
    @Mock private ServicioRepository servicios;
    @Mock private DisponibilidadService disponibilidad;
    @Mock private ServicioCompatibilidadService compatibilidad;
    private SolicitudService service;

    @BeforeEach
    void preparar() {
        service = new SolicitudService(solicitudes, usuarios, mascotas, servicios, new SolicitudMapper(),
                disponibilidad, compatibilidad, CLOCK);
    }

    @Test
    void crearUsaClienteAutenticadoYEstadoInicial() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente()));
        when(mascotas.findByIdAndPropietarioId(1L, 101L)).thenReturn(Optional.of(mascota()));
        when(servicios.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(servicio()));
        when(disponibilidad.validarInicio(any(), eq(30))).thenReturn(LocalDateTime.of(2099, 11, 22, 11, 0));
        when(solicitudes.saveAndFlush(any())).thenAnswer(invocation -> {
            Solicitud solicitud = invocation.getArgument(0);
            solicitud.setId(15L);
            return solicitud;
        });
        var response = service.crear(creacion(), actor("CLIENTE"));
        assertEquals(101L, response.getClienteId());
        assertEquals("Cuenta 101", response.getClienteNombre());
        assertEquals("cuenta-101@ejemplo.cl", response.getClienteCorreo());
        assertEquals("CITA", response.getTipo());
        assertEquals(EstadoSolicitud.PENDIENTE, response.getEstado());
        assertEquals("Firulais", response.getMascota());
        assertEquals(2L, response.getServicioId());
        assertEquals(new java.math.BigDecimal("15000"), response.getPrecioHistorico());
        assertEquals(30, response.getDuracionReservadaMinutos());
        assertEquals(LocalDateTime.of(2099, 11, 22, 11, 0), response.getFechaHoraFin());
        assertEquals("NUEVA", response.getOrigen());
    }

    @Test
    void mascotaAjenaInexistenteOInactivaDevuelve404() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente()));
        when(mascotas.findByIdAndPropietarioId(1L, 101L)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.crear(creacion(), actor("CLIENTE")));

        Mascota inactiva = mascota();
        inactiva.setActivo(false);
        when(mascotas.findByIdAndPropietarioId(1L, 101L)).thenReturn(Optional.of(inactiva));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.crear(creacion(), actor("CLIENTE")));
    }

    @Test
    void servicioInexistenteInactivoYConCoordinacionSeRechaza() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente()));
        when(mascotas.findByIdAndPropietarioId(1L, 101L)).thenReturn(Optional.of(mascota()));
        when(servicios.findByIdAndActivoTrue(2L)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.crear(creacion(), actor("CLIENTE")));

        Servicio coordinado = servicio();
        coordinado.setRequiereCoordinacion(true);
        when(servicios.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(coordinado));
        assertStatus(HttpStatus.CONFLICT, () -> service.crear(creacion(), actor("CLIENTE")));
    }

    @Test
    void fechaDebeSerEstrictamenteFuturaEnSantiago() {
        for (LocalDateTime fecha : new LocalDateTime[] {null, LocalDateTime.now(CLOCK), LocalDateTime.now(CLOCK).minusMinutes(1)}) {
            var request = creacion();
            request.setFechaHora(fecha);
            assertStatus(HttpStatus.BAD_REQUEST, () -> service.crear(request, actor("CLIENTE")));
        }
        verifyNoInteractions(solicitudes, usuarios);
    }

    @Test
    void listadoClienteFiltraEnRepositorio() {
        when(solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(101L)).thenReturn(List.of(solicitud(EstadoSolicitud.PENDIENTE)));
        assertEquals(1, service.listar(actor("CLIENTE")).size());
        verify(solicitudes).findByClienteIdOrderByFechaHoraAscIdAsc(101L);
        verify(solicitudes, never()).findAllByOrderByFechaHoraAscIdAsc();
    }

    @Test
    void personalListaTodasLasCitas() {
        when(solicitudes.findAllByOrderByFechaHoraAscIdAsc()).thenReturn(List.of());
        assertTrue(service.listar(actor("RECEPCIONISTA")).isEmpty());
        assertTrue(service.listar(actor("ADMIN")).isEmpty());
    }

    @Test
    void solicitudAjenaOInexistenteDevuelve404SinConsultaGlobal() {
        when(solicitudes.findByIdAndClienteId(15L, 101L)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.obtenerPorId(15L, actor("CLIENTE")));
        verify(solicitudes, never()).findById(any());
    }

    @Test
    void clientePuedeConsultarSuSolicitud() {
        when(solicitudes.findByIdAndClienteId(15L, 101L)).thenReturn(Optional.of(solicitud(EstadoSolicitud.PENDIENTE)));
        assertEquals(15L, service.obtenerPorId(15L, actor("CLIENTE")).getId());
    }

    static Stream<Arguments> transiciones() {
        return Stream.of(EstadoSolicitud.values()).flatMap(origen -> Stream.of(EstadoSolicitud.values())
                .map(destino -> Arguments.of(origen, destino)));
    }

    @ParameterizedTest
    @MethodSource("transiciones")
    void compruebaTodasLasTransiciones(EstadoSolicitud origen, EstadoSolicitud destino) {
        Solicitud solicitud = solicitud(origen);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        var request = cambio(destino);
        boolean idempotente = origen == EstadoSolicitud.CANCELADA && destino == EstadoSolicitud.CANCELADA;
        boolean permitida = idempotente || switch (origen) {
            case PENDIENTE -> List.of(EstadoSolicitud.CONFIRMADA, EstadoSolicitud.REPROGRAMADA, EstadoSolicitud.CANCELADA).contains(destino);
            case CONFIRMADA -> List.of(EstadoSolicitud.REPROGRAMADA, EstadoSolicitud.COMPLETADA, EstadoSolicitud.CANCELADA).contains(destino);
            case REPROGRAMADA -> List.of(EstadoSolicitud.CONFIRMADA, EstadoSolicitud.CANCELADA).contains(destino);
            case COMPLETADA, CANCELADA -> false;
        };
        if (permitida) {
            if (!idempotente) {
                when(solicitudes.saveAndFlush(solicitud)).thenReturn(solicitud);
            }
            assertEquals(destino, service.cambiarEstado(15L, request, actor("RECEPCIONISTA")).getEstado());
            if (idempotente) {
                verify(solicitudes, never()).saveAndFlush(any());
            }
            if (destino == EstadoSolicitud.REPROGRAMADA) {
                assertEquals(request.getFechaHora(), solicitud.getFechaHora());
            }
        } else {
            assertStatus(HttpStatus.CONFLICT, () -> service.cambiarEstado(15L, request, actor("RECEPCIONISTA")));
            assertEquals(origen, solicitud.getEstado());
            verify(solicitudes, never()).saveAndFlush(any());
        }
    }

    @Test
    void reprogramarExigeFechaFuturaYOtrosEstadosNoAceptanFecha() {
        var request = cambio(EstadoSolicitud.REPROGRAMADA);
        request.setFechaHora(null);
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.cambiarEstado(15L, request, actor("ADMIN")));
        request.setFechaHora(LocalDateTime.now(CLOCK).minusDays(1));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.cambiarEstado(15L, request, actor("ADMIN")));
        request.setEstado(EstadoSolicitud.CONFIRMADA);
        request.setFechaHora(LocalDateTime.now(CLOCK).plusDays(1));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.cambiarEstado(15L, request, actor("ADMIN")));
        verifyNoInteractions(solicitudes);
    }

    @Test
    void reprogramarCitaNuevaConservaSnapshotsYRecalculaFin() {
        Solicitud solicitud = solicitud(EstadoSolicitud.CONFIRMADA);
        solicitud.setMascotaRelacionada(mascota());
        solicitud.setServicio(servicio());
        solicitud.setServicioNombreHistorico("Consulta general");
        solicitud.setPrecioHistorico(new java.math.BigDecimal("15000"));
        solicitud.setDuracionReservadaMinutos(30);
        solicitud.setFechaHoraFin(LocalDateTime.of(2099, 11, 22, 11, 0));
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        when(disponibilidad.validarInicio(any(), eq(30))).thenReturn(LocalDateTime.of(2099, 12, 10, 12, 15));
        when(solicitudes.saveAndFlush(solicitud)).thenReturn(solicitud);

        service.cambiarEstado(15L, cambio(EstadoSolicitud.REPROGRAMADA), actor("ADMIN"));

        assertEquals(new java.math.BigDecimal("15000"), solicitud.getPrecioHistorico());
        assertEquals(30, solicitud.getDuracionReservadaMinutos());
        assertEquals(LocalDateTime.of(2099, 12, 10, 12, 15), solicitud.getFechaHoraFin());
        assertEquals("Consulta general", solicitud.getServicioNombreHistorico());
    }

    @Test
    void reprogramarSolicitudHistoricaNoInventaDuracionNiFechaFin() {
        Solicitud solicitud = solicitud(EstadoSolicitud.CONFIRMADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        doNothing().when(disponibilidad).validarInicioSinDuracion(any());
        when(solicitudes.saveAndFlush(solicitud)).thenReturn(solicitud);

        service.cambiarEstado(15L, cambio(EstadoSolicitud.REPROGRAMADA), actor("ADMIN"));

        assertNull(solicitud.getDuracionReservadaMinutos());
        assertNull(solicitud.getFechaHoraFin());
        assertNull(solicitud.getPrecioHistorico());
    }

    @Test
    void permisosSeCompruebanTambienEnServicio() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> service.listar(null));
        for (String rol : List.of("VENDEDOR", "ENCARGADO")) {
            assertStatus(HttpStatus.FORBIDDEN, () -> service.listar(actor(rol)));
        }
        assertStatus(HttpStatus.FORBIDDEN, () -> service.crear(creacion(), actor("ADMIN")));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.CONFIRMADA), actor("CLIENTE")));
        for (String rol : List.of("CLIENTE", "RECEPCIONISTA")) {
            assertStatus(HttpStatus.FORBIDDEN, () -> service.eliminar(15L, actor(rol)));
        }
        verifyNoInteractions(solicitudes, usuarios);
    }

    @Test
    void inexistenteDevuelve404EnOperacionesDelPersonal() {
        when(solicitudes.findById(15L)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.obtenerPorId(15L, actor("ADMIN")));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.CONFIRMADA), actor("ADMIN")));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.eliminar(15L, actor("ADMIN")));
    }

    @Test
    void eliminarCancelaLogicamenteYHaceFlushParaControlarVersion() {
        Solicitud solicitud = solicitud(EstadoSolicitud.PENDIENTE);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        service.eliminar(15L, actor("ADMIN"));
        var orden = inOrder(solicitudes);
        assertEquals(EstadoSolicitud.CANCELADA, solicitud.getEstado());
        orden.verify(solicitudes).saveAndFlush(solicitud);
        verify(solicitudes, never()).delete(any());
    }

    @Test
    void eliminarCitaYaCanceladaEsIdempotente() {
        Solicitud solicitud = solicitud(EstadoSolicitud.CANCELADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));

        service.eliminar(15L, actor("ADMIN"));

        verify(solicitudes, never()).saveAndFlush(any());
        verify(solicitudes, never()).delete(any());
    }

    @Test
    void eliminarCitaCompletadaDevuelve409() {
        Solicitud solicitud = solicitud(EstadoSolicitud.COMPLETADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));

        assertStatus(HttpStatus.CONFLICT, () -> service.eliminar(15L, actor("ADMIN")));
        verify(solicitudes, never()).saveAndFlush(any());
        verify(solicitudes, never()).delete(any());
    }

    @Test
    void conflictoOptimistaSePropagaSinReintentoAutomatico() {
        Solicitud solicitud = solicitud(EstadoSolicitud.CONFIRMADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        when(solicitudes.saveAndFlush(solicitud)).thenThrow(new ObjectOptimisticLockingFailureException(Solicitud.class, 15L));
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.COMPLETADA), actor("ADMIN")));
        verify(solicitudes, times(1)).saveAndFlush(solicitud);
    }

    @Test
    void vistaAntiguaSeValidaContraEstadoActualPeroNoDetectaTodaDesactualizacion() {
        Solicitud solicitud = solicitud(EstadoSolicitud.REPROGRAMADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        assertStatus(HttpStatus.CONFLICT, () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.COMPLETADA), actor("ADMIN")));
        // Si otra operación ya la confirmó nuevamente, el DTO sin versión no identifica la vista antigua.
        solicitud.setEstado(EstadoSolicitud.CONFIRMADA);
        when(solicitudes.saveAndFlush(solicitud)).thenReturn(solicitud);
        assertEquals(EstadoSolicitud.COMPLETADA,
                service.cambiarEstado(15L, cambio(EstadoSolicitud.COMPLETADA), actor("ADMIN")).getEstado());
    }

    private void assertStatus(HttpStatus status, org.junit.jupiter.api.function.Executable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action).getStatusCode());
    }

    private Authentication actor(String rol) {
        return new TestingAuthenticationToken("101", null, "ROLE_" + rol);
    }

    private Usuario cliente() {
        return Usuario.builder().id(101L).nombre("Cuenta 101").correo("cuenta-101@ejemplo.cl").activo(true).rol("CLIENTE").build();
    }

    private Solicitud solicitud(EstadoSolicitud estado) {
        Solicitud solicitud = new Solicitud();
        solicitud.setId(15L);
        solicitud.setCliente(cliente());
        solicitud.setEstado(estado);
        solicitud.setMascota("Firulais");
        solicitud.setMotivo("Consulta general: Control anual");
        solicitud.setFechaHora(LocalDateTime.of(2099, 11, 22, 10, 30));
        return solicitud;
    }

    private SolicitudRequest creacion() {
        SolicitudRequest request = new SolicitudRequest();
        request.setMascotaId(1L);
        request.setServicioId(2L);
        request.setMotivo("Consulta general: Control anual");
        request.setFechaHora(LocalDateTime.of(2099, 11, 22, 10, 30));
        return request;
    }

    private Mascota mascota() {
        Mascota mascota = new Mascota();
        mascota.setId(1L);
        mascota.setNombre("Firulais");
        mascota.setActivo(true);
        mascota.setEspecie(EspecieMascota.builder().id(1L).codigo("PERRO").build());
        return mascota;
    }

    private Servicio servicio() {
        return Servicio.builder().id(2L).codigo("SV001").nombre("Consulta general")
                .duracionMinutos(30).precio(new java.math.BigDecimal("15000"))
                .activo(true).requiereCoordinacion(false).build();
    }

    private SolicitudEstadoRequest cambio(EstadoSolicitud estado) {
        SolicitudEstadoRequest request = new SolicitudEstadoRequest();
        request.setEstado(estado);
        if (estado == EstadoSolicitud.REPROGRAMADA) {
            request.setFechaHora(LocalDateTime.of(2099, 12, 10, 11, 45));
        }
        return request;
    }
}
