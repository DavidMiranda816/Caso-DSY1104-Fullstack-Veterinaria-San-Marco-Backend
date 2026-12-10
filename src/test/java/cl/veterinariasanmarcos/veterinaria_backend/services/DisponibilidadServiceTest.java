package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.model.HorarioAtencion;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.repository.HorarioAtencionRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;

@ExtendWith(MockitoExtension.class)
class DisponibilidadServiceTest {
    private static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 7);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZONA);

    @Mock private ServicioRepository servicios;
    @Mock private HorarioAtencionRepository horarios;
    @Mock private AgendaOcupacionService ocupacion;
    private DisponibilidadService service;

    @BeforeEach
    void setUp() {
        service = new DisponibilidadService(servicios, horarios, CLOCK);
    }

    @Test
    void generaIntervalosYPermiteFinalizarExactamenteAlCierre() {
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(30, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(9, 18)));

        var response = service.consultar(1L, FECHA);

        assertEquals(LocalTime.of(9, 0), response.getHorasInicio().get(0));
        assertEquals(LocalTime.of(17, 30), response.getHorasInicio().get(response.getHorasInicio().size() - 1));
        assertEquals(35, response.getHorasInicio().size());
        assertFalse(response.getDisponibilidadReal());
    }

    @Test
    void calculaUltimoInicioSegunDuracionReal() {
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(90, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(9, 18)));

        var response = service.consultar(1L, FECHA);

        assertEquals(LocalTime.of(16, 30), response.getHorasInicio().get(response.getHorasInicio().size() - 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 10, 15, 20, 30, 40, 45, 60, 90, 120})
    void respetaDuracionesYNoSuperaElCierre(int duracion) {
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(duracion, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(9, 18)));

        var response = service.consultar(1L, FECHA);

        LocalTime ultimo = response.getHorasInicio().get(response.getHorasInicio().size() - 1);
        assertTrue(ultimo.plusMinutes(duracion).compareTo(LocalTime.of(18, 0)) <= 0);
        assertEquals(0, ultimo.getMinute() % 15);
    }

    @Test
    void domingoNoTieneHorarios() {
        LocalDate domingo = LocalDate.of(2026, 12, 6);
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(30, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(7)).thenReturn(Optional.empty());

        var response = service.consultar(1L, domingo);

        assertFalse(response.getDisponible());
        assertTrue(response.getHorasInicio().isEmpty());
    }

    @Test
    void diaActivoSinConfiguracionNoTieneHorarios() {
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(30, false)));
        HorarioAtencion horarioInactivo = horario(9, 18);
        horarioInactivo.setActivo(false);
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horarioInactivo));

        var response = service.consultar(1L, FECHA);

        assertFalse(response.getDisponible());
        assertTrue(response.getHorasInicio().isEmpty());
    }

    @Test
    void excluyeHorasPasadasEIgualesAlInstanteActual() {
        Clock clock = Clock.fixed(java.time.LocalDateTime.of(2026, 12, 7, 12, 0)
                .atZone(ZONA).toInstant(), ZONA);
        service = new DisponibilidadService(servicios, horarios, clock);
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(30, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(9, 18)));

        var response = service.consultar(1L, FECHA);

        assertEquals(LocalTime.of(12, 15), response.getHorasInicio().get(0));
    }

    @Test
    void rechazaFechaPasadaServicioInactivoYCoordinacion() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.consultar(1L, FECHA.minusDays(3)));

        when(servicios.findByIdAndActivoTrue(2L)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.consultar(2L, FECHA));

        when(servicios.findByIdAndActivoTrue(3L)).thenReturn(Optional.of(servicio(30, true)));
        assertStatus(HttpStatus.CONFLICT, () -> service.consultar(3L, FECHA));
    }

    @Test
    void duracionSuperiorAJornadaNoGeneraHorarios() {
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(600, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(9, 18)));

        var response = service.consultar(1L, FECHA);

        assertTrue(response.getHorasInicio().isEmpty());
    }

    @Test
    void duracionQueCruzaMedianocheNoGeneraHorarios() {
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(60, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(23, 23, 30)));

        var response = service.consultar(1L, FECHA);

        assertTrue(response.getHorasInicio().isEmpty());
    }

    @Test
    void disponibilidadRealConsultaOcupacionUnaVezYNoAdquiereMutex() {
        service = new DisponibilidadService(servicios, horarios, ocupacion, CLOCK);
        when(servicios.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(servicio(30, false)));
        when(horarios.findByDiaSemanaAndActivoTrue(1)).thenReturn(Optional.of(horario(9, 18)));
        when(ocupacion.ocupantesDia(FECHA, false)).thenReturn(java.util.List.of());

        var response = service.consultar(1L, FECHA);

        assertTrue(response.getDisponibilidadReal());
        assertTrue(response.getHorasInicio().isEmpty());
        verify(ocupacion).ocupantesDia(FECHA, false);
        verify(ocupacion, org.mockito.Mockito.never()).ocupantesDia(FECHA, true);
    }

    private Servicio servicio(int duracion, boolean coordinacion) {
        Servicio servicio = new Servicio();
        servicio.setId(1L);
        servicio.setDuracionMinutos(duracion);
        servicio.setRequiereCoordinacion(coordinacion);
        return servicio;
    }

    private HorarioAtencion horario(int apertura, int cierre) {
        return horario(apertura, cierre, 0);
    }

    private HorarioAtencion horario(int apertura, int cierre, int minutoCierre) {
        HorarioAtencion horario = new HorarioAtencion();
        horario.setDiaSemana(1);
        horario.setHoraApertura(LocalTime.of(apertura, 0));
        horario.setHoraCierre(LocalTime.of(cierre, minutoCierre));
        horario.setActivo(true);
        return horario;
    }

    private void assertStatus(HttpStatus status, org.junit.jupiter.api.function.Executable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action).getStatusCode());
    }
}
