package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class SolicitudServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-11-26T13:00:00Z"),
            ZoneOffset.UTC);
    @Mock private SolicitudRepository solicitudes;
    @Mock private UsuarioRepository usuarios;
    private SolicitudService service;

    @BeforeEach
    void preparar() {
        service = new SolicitudService(solicitudes, usuarios, new SolicitudMapper(), CLOCK);
    }

    @Test
    void crearUsaClienteAutenticadoYEstadoInicial() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente()));
        when(solicitudes.saveAndFlush(any())).thenAnswer(invocation -> {
            Solicitud solicitud = invocation.getArgument(0);
            solicitud.setId(15L);
            return solicitud;
        });
        var response = service.crear(creacion(), 101L);
        assertEquals(101L, response.getClienteId());
        assertEquals("Cuenta 101", response.getClienteNombre());
        assertEquals("cuenta-101@ejemplo.cl", response.getClienteCorreo());
        assertEquals("CITA", response.getTipo());
        assertEquals(EstadoSolicitud.PENDIENTE, response.getEstado());
        assertEquals("Firulais", response.getMascota());
    }

    @Test
    void fechaDebeSerEstrictamenteFuturaSegunElRelojConfigurado() {
        for (LocalDateTime fecha : new LocalDateTime[] {null, LocalDateTime.now(CLOCK), LocalDateTime.now(CLOCK).minusMinutes(1)}) {
            var request = creacion();
            request.setFechaHora(fecha);
            assertType(ApplicationException.Type.INVALID_INPUT, () -> service.crear(request, 101L));
        }
        verifyNoInteractions(solicitudes, usuarios);
    }

    @Test
    void listadoClienteFiltraEnRepositorio() {
        when(solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(101L)).thenReturn(List.of(solicitud(EstadoSolicitud.PENDIENTE)));
        assertEquals(1, service.listarPorCliente(101L).size());
        verify(solicitudes).findByClienteIdOrderByFechaHoraAscIdAsc(101L);
        verify(solicitudes, never()).findAllByOrderByFechaHoraAscIdAsc();
    }

    @Test
    void personalListaTodasLasCitas() {
        when(solicitudes.findAllByOrderByFechaHoraAscIdAsc()).thenReturn(List.of());
        assertTrue(service.listarTodas().isEmpty());
    }

    @Test
    void solicitudAjenaOInexistenteDevuelve404SinConsultaGlobal() {
        when(solicitudes.findByIdAndClienteId(15L, 101L)).thenReturn(Optional.empty());
        assertType(ApplicationException.Type.NOT_FOUND,
                () -> service.obtenerPorIdDeCliente(15L, 101L));
        verify(solicitudes, never()).findById(any());
    }

    @Test
    void clientePuedeConsultarSuSolicitud() {
        when(solicitudes.findByIdAndClienteId(15L, 101L)).thenReturn(Optional.of(solicitud(EstadoSolicitud.PENDIENTE)));
        assertEquals(15L, service.obtenerPorIdDeCliente(15L, 101L).getId());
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
        boolean permitida = switch (origen) {
            case PENDIENTE -> List.of(EstadoSolicitud.CONFIRMADA, EstadoSolicitud.REPROGRAMADA, EstadoSolicitud.CANCELADA).contains(destino);
            case CONFIRMADA -> List.of(EstadoSolicitud.REPROGRAMADA, EstadoSolicitud.COMPLETADA, EstadoSolicitud.CANCELADA).contains(destino);
            case REPROGRAMADA -> List.of(EstadoSolicitud.CONFIRMADA, EstadoSolicitud.CANCELADA).contains(destino);
            case COMPLETADA, CANCELADA -> false;
        };
        if (permitida) {
            when(solicitudes.saveAndFlush(solicitud)).thenReturn(solicitud);
            assertEquals(destino, service.cambiarEstado(15L, request).getEstado());
            if (destino == EstadoSolicitud.REPROGRAMADA) {
                assertEquals(request.getFechaHora(), solicitud.getFechaHora());
            }
        } else {
            assertType(ApplicationException.Type.CONFLICT,
                    () -> service.cambiarEstado(15L, request));
            assertEquals(origen, solicitud.getEstado());
            verify(solicitudes, never()).saveAndFlush(any());
        }
    }

    @Test
    void reprogramarExigeFechaFuturaYOtrosEstadosNoAceptanFecha() {
        var request = cambio(EstadoSolicitud.REPROGRAMADA);
        request.setFechaHora(null);
        assertType(ApplicationException.Type.INVALID_INPUT,
                () -> service.cambiarEstado(15L, request));
        request.setFechaHora(LocalDateTime.now(CLOCK).minusDays(1));
        assertType(ApplicationException.Type.INVALID_INPUT,
                () -> service.cambiarEstado(15L, request));
        request.setEstado(EstadoSolicitud.CONFIRMADA);
        request.setFechaHora(LocalDateTime.now(CLOCK).plusDays(1));
        assertType(ApplicationException.Type.INVALID_INPUT,
                () -> service.cambiarEstado(15L, request));
        verifyNoInteractions(solicitudes);
    }

    @Test
    void inexistenteDevuelve404EnOperacionesDelPersonal() {
        when(solicitudes.findById(15L)).thenReturn(Optional.empty());
        assertType(ApplicationException.Type.NOT_FOUND, () -> service.obtenerPorId(15L));
        assertType(ApplicationException.Type.NOT_FOUND,
                () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.CONFIRMADA)));
        assertType(ApplicationException.Type.NOT_FOUND, () -> service.eliminar(15L));
    }

    @Test
    void eliminarCargaLaEntidadYHaceFlushParaControlarVersion() {
        Solicitud solicitud = solicitud(EstadoSolicitud.PENDIENTE);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        service.eliminar(15L);
        var orden = inOrder(solicitudes);
        orden.verify(solicitudes).delete(solicitud);
        orden.verify(solicitudes).flush();
    }

    @Test
    void conflictoOptimistaSePropagaSinReintentoAutomatico() {
        Solicitud solicitud = solicitud(EstadoSolicitud.CONFIRMADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        when(solicitudes.saveAndFlush(solicitud)).thenThrow(new ObjectOptimisticLockingFailureException(Solicitud.class, 15L));
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.COMPLETADA)));
        verify(solicitudes, times(1)).saveAndFlush(solicitud);
    }

    @Test
    void vistaAntiguaSeValidaContraEstadoActualPeroNoDetectaTodaDesactualizacion() {
        Solicitud solicitud = solicitud(EstadoSolicitud.REPROGRAMADA);
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        assertType(ApplicationException.Type.CONFLICT,
                () -> service.cambiarEstado(15L, cambio(EstadoSolicitud.COMPLETADA)));
        // Si otra operación ya la confirmó nuevamente, el DTO sin versión no identifica la vista antigua.
        solicitud.setEstado(EstadoSolicitud.CONFIRMADA);
        when(solicitudes.saveAndFlush(solicitud)).thenReturn(solicitud);
        assertEquals(EstadoSolicitud.COMPLETADA,
                service.cambiarEstado(15L, cambio(EstadoSolicitud.COMPLETADA)).getEstado());
    }

    private void assertType(
            ApplicationException.Type type,
            org.junit.jupiter.api.function.Executable action) {
        assertEquals(type, assertThrows(ApplicationException.class, action).getType());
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
        request.setMascota(" Firulais ");
        request.setMotivo("Consulta general: Control anual");
        request.setFechaHora(LocalDateTime.of(2099, 11, 22, 10, 30));
        return request;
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
