package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.HorarioAtencion;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;

class AgendaOcupacionServiceTest {
    private static final LocalDate DIA = LocalDate.of(2026, 12, 8);
    private SolicitudRepository solicitudes;
    private AgendaOcupacionService service;
    private HorarioAtencion horario;

    @BeforeEach
    void setUp() {
        solicitudes = mock(SolicitudRepository.class);
        service = new AgendaOcupacionService(solicitudes);
        horario = new HorarioAtencion();
        horario.setHoraApertura(LocalTime.of(9, 0));
        horario.setHoraCierre(LocalTime.of(18, 0));
        horario.setActivo(true);
    }

    @Test
    void permiteIntervalosContiguos() {
        Solicitud existente = solicitud(10, 0, 10, 30, 1L);
        assertTrue(service.disponible(List.of(existente), DIA.atTime(10, 30),
                DIA.atTime(11, 0), null, horario));
    }

    @Test
    void rechazaSuperposicionParcial() {
        Solicitud existente = solicitud(10, 0, 10, 30, 1L);
        assertFalse(service.disponible(List.of(existente), DIA.atTime(10, 15),
                DIA.atTime(10, 45), null, horario));
    }

    @Test
    void rechazaSuperposicionTotalYMismoInicio() {
        Solicitud existente = solicitud(10, 0, 11, 0, 1L);
        assertFalse(service.disponible(List.of(existente), DIA.atTime(9, 0),
                DIA.atTime(12, 0), null, horario));
        assertFalse(service.disponible(List.of(existente), DIA.atTime(10, 0),
                DIA.atTime(10, 30), null, horario));
    }

    @Test
    void historicaAlCierreOBajoJornadaBloqueaSoloLaJornada() {
        Solicitud alCierre = new Solicitud();
        alCierre.setFechaHora(DIA.atTime(18, 0));
        alCierre.setEstado(EstadoSolicitud.CONFIRMADA);
        assertFalse(service.disponible(List.of(alCierre), DIA.atTime(9, 0),
                DIA.atTime(9, 30), null, horario));
    }

    @Test
    void respetaDuracionesNoMultiploDeQuince() {
        Solicitud existente = solicitud(10, 0, 10, 35, 1L);
        assertFalse(service.disponible(List.of(existente), DIA.atTime(10, 30),
                DIA.atTime(11, 0), null, horario));
    }

    @Test
    void excluyeLaSolicitudPropiaDuranteReprogramacion() {
        Solicitud existente = solicitud(10, 0, 10, 30, 7L);
        assertTrue(service.disponible(List.of(existente), DIA.atTime(10, 0),
                DIA.atTime(10, 30), 7L, horario));
    }

    @Test
    void historicaAntesDeAperturaBloqueaLaJornada() {
        Solicitud historica = new Solicitud();
        historica.setId(2L);
        historica.setFechaHora(DIA.atTime(8, 0));
        historica.setEstado(EstadoSolicitud.PENDIENTE);
        assertFalse(service.disponible(List.of(historica), DIA.atTime(9, 0),
                DIA.atTime(9, 30), null, horario));
    }

    @Test
    void consultaOcupantesUnaSolaVezPorJornada() {
        when(solicitudes.findOcupantesDelDia(Mockito.any(), Mockito.any())).thenReturn(List.of());
        assertTrue(service.disponible(DIA.atTime(10, 0), DIA.atTime(10, 30), null, horario, false));
        verify(solicitudes).findOcupantesDelDia(DIA.atStartOfDay(), DIA.plusDays(1).atStartOfDay());
    }

    @Test
    void usaConsultaBloqueanteParaLaRevalidacionDeEscritura() {
        Solicitud existente = solicitud(10, 0, 10, 30, 1L);
        when(solicitudes.findOcupantesDelDiaForUpdate(Mockito.any(), Mockito.any()))
                .thenReturn(List.of(existente));

        assertFalse(service.disponible(DIA.atTime(10, 15), DIA.atTime(10, 45), null, horario, true));

        verify(solicitudes).findOcupantesDelDiaForUpdate(DIA.atStartOfDay(), DIA.plusDays(1).atStartOfDay());
    }

    private Solicitud solicitud(int inicioHora, int inicioMinuto, int finHora, int finMinuto, Long id) {
        Solicitud solicitud = new Solicitud();
        solicitud.setId(id);
        solicitud.setFechaHora(DIA.atTime(inicioHora, inicioMinuto));
        solicitud.setFechaHoraFin(DIA.atTime(finHora, finMinuto));
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        return solicitud;
    }
}
