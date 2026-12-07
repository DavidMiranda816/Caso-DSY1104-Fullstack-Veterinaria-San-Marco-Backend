package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudResponse;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class SolicitudServiceMutexTest {
    private static final LocalDateTime INICIO = LocalDateTime.of(2099, 11, 22, 10, 30);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"),
            ZoneId.of("America/Santiago"));

    @Mock private SolicitudRepository solicitudes;
    @Mock private UsuarioRepository usuarios;
    @Mock private MascotaRepository mascotas;
    @Mock private ServicioRepository servicios;
    @Mock private SolicitudMapper mapper;
    @Mock private DisponibilidadService disponibilidad;
    @Mock private ServicioCompatibilidadService compatibilidad;
    @Mock private AgendaBloqueoService bloqueo;
    @Mock private ObjectProvider<AgendaBloqueoService> proveedorBloqueo;
    private SolicitudService service;

    @BeforeEach
    void setUp() {
        when(proveedorBloqueo.getObject()).thenReturn(bloqueo);
        service = new SolicitudService(solicitudes, usuarios, mascotas, servicios, mapper, disponibilidad,
                compatibilidad, proveedorBloqueo, CLOCK);
    }

    @Test
    void crearAdquiereMutexAntesDeCargarDatosYValidarOcupacion() {
        Usuario cliente = Usuario.builder().id(7L).rol("CLIENTE").activo(true).build();
        Mascota mascota = new Mascota();
        mascota.setId(3L);
        mascota.setNombre("Firulais");
        mascota.setActivo(true);
        Servicio servicio = Servicio.builder().id(4L).nombre("Consulta").duracionMinutos(30)
                .precio(new BigDecimal("15000")).activo(true).requiereCoordinacion(false).build();
        SolicitudRequest request = new SolicitudRequest();
        request.setMascotaId(3L);
        request.setServicioId(4L);
        request.setFechaHora(INICIO);
        request.setMotivo("Control");
        Solicitud guardada = new Solicitud();
        when(usuarios.findById(7L)).thenReturn(Optional.of(cliente));
        when(mascotas.findByIdAndPropietarioIdForUpdate(3L, 7L)).thenReturn(Optional.of(mascota));
        when(servicios.findByIdAndActivoTrueForUpdate(4L)).thenReturn(Optional.of(servicio));
        when(disponibilidad.validarInicioActual(INICIO, 30)).thenReturn(INICIO.plusMinutes(30));
        when(solicitudes.saveAndFlush(any())).thenReturn(guardada);
        when(mapper.toResponse(guardada)).thenReturn(mock(SolicitudResponse.class));

        service.crear(request, new TestingAuthenticationToken("7", null, "ROLE_CLIENTE"));

        InOrder order = inOrder(bloqueo, usuarios, mascotas, servicios, disponibilidad);
        order.verify(bloqueo).adquirir();
        order.verify(usuarios).findById(7L);
        order.verify(mascotas).findByIdAndPropietarioIdForUpdate(3L, 7L);
        order.verify(servicios).findByIdAndActivoTrueForUpdate(4L);
        order.verify(disponibilidad).validarInicioActual(INICIO, 30);
        order.verify(disponibilidad).validarDisponibilidad(INICIO, INICIO.plusMinutes(30), null);
    }

    @Test
    void reprogramacionConflictivaConservaLaReservaOriginal() {
        Solicitud original = new Solicitud();
        original.setId(9L);
        original.setEstado(EstadoSolicitud.PENDIENTE);
        original.setFechaHora(INICIO);
        original.setFechaHoraFin(INICIO.plusMinutes(30));
        original.setDuracionReservadaMinutos(30);
        original.setPrecioHistorico(new BigDecimal("15000"));
        original.setMascota("Firulais");
        original.setServicioNombreHistorico("Consulta");
        when(solicitudes.findByIdForUpdate(9L)).thenReturn(Optional.of(original));
        LocalDateTime nueva = INICIO.plusDays(1);
        when(disponibilidad.validarInicioActual(nueva, 30)).thenReturn(nueva.plusMinutes(30));
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "ocupado"))
                .when(disponibilidad).validarDisponibilidad(nueva, nueva.plusMinutes(30), 9L);
        SolicitudEstadoRequest request = new SolicitudEstadoRequest();
        request.setEstado(EstadoSolicitud.REPROGRAMADA);
        request.setFechaHora(nueva);

        assertThrows(ResponseStatusException.class,
                () -> service.cambiarEstado(9L, request,
                        new TestingAuthenticationToken("1", null, "ROLE_RECEPCIONISTA")));

        assertEquals(INICIO, original.getFechaHora());
        assertEquals(INICIO.plusMinutes(30), original.getFechaHoraFin());
        assertEquals(EstadoSolicitud.PENDIENTE, original.getEstado());
        verify(solicitudes, org.mockito.Mockito.never()).saveAndFlush(any());
    }
}
