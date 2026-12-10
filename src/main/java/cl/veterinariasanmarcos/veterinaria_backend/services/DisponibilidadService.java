package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.DisponibilidadResponse;
import cl.veterinariasanmarcos.veterinaria_backend.model.HorarioAtencion;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.repository.HorarioAtencionRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;

@Service
@Transactional(readOnly = true)
public class DisponibilidadService {
    static final ZoneId ZONA_HORARIA = ZoneId.of("America/Santiago");
    private static final int INTERVALO_MINUTOS = 15;

    private final ServicioRepository servicios;
    private final HorarioAtencionRepository horarios;
    private final AgendaOcupacionService ocupacion;
    private final Clock clock;

    public DisponibilidadService(ServicioRepository servicios, HorarioAtencionRepository horarios) {
        this(servicios, horarios, null, Clock.system(ZONA_HORARIA));
    }

    DisponibilidadService(ServicioRepository servicios, HorarioAtencionRepository horarios, Clock clock) {
        this(servicios, horarios, null, clock);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DisponibilidadService(ServicioRepository servicios, HorarioAtencionRepository horarios,
            AgendaOcupacionService ocupacion) {
        this(servicios, horarios, ocupacion, Clock.system(ZONA_HORARIA));
    }

    DisponibilidadService(ServicioRepository servicios, HorarioAtencionRepository horarios,
            AgendaOcupacionService ocupacion, Clock clock) {
        this.servicios = servicios;
        this.horarios = horarios;
        this.ocupacion = ocupacion;
        this.clock = clock.withZone(ZONA_HORARIA);
    }

    public DisponibilidadResponse consultar(Long servicioId, LocalDate fecha) {
        if (fecha == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha es obligatoria");
        }

        LocalDateTime ahora = LocalDateTime.now(clock);
        if (fecha.isBefore(ahora.toLocalDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha no puede ser pasada");
        }

        Servicio servicio = servicios.findByIdAndActivoTrue(servicioId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Servicio no encontrado"));
        if (Boolean.TRUE.equals(servicio.getRequiereCoordinacion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El servicio requiere coordinación directa con recepción");
        }

        HorarioAtencion horario = horarios.findByDiaSemanaAndActivoTrue(fecha.getDayOfWeek().getValue())
                .orElse(null);
        List<cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud> ocupantes = horario == null
                || !Boolean.TRUE.equals(horario.getActivo()) || ocupacion == null
                        ? List.of() : ocupacion.ocupantesDia(fecha, false);
        List<LocalTime> horas = horario == null || !Boolean.TRUE.equals(horario.getActivo())
                ? List.of() : calcularHoras(servicio, horario, fecha, ahora, ocupantes);
        return DisponibilidadResponse.builder()
                .servicioId(servicio.getId())
                .fecha(fecha)
                .zonaHoraria(ZONA_HORARIA.getId())
                .duracionMinutos(servicio.getDuracionMinutos())
                .requiereCoordinacion(false)
                .disponible(!horas.isEmpty())
                .disponibilidadReal(ocupacion != null)
                .horasInicio(horas)
                .build();
    }

    public LocalDateTime validarInicioActual(LocalDateTime inicio, int duracionMinutos) {
        if (inicio != null) {
            horarios.findByDiaSemanaAndActivoTrueForUpdate(inicio.getDayOfWeek().getValue())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "El día no tiene atención disponible"));
        }
        return validarInicio(inicio, duracionMinutos);
    }

    public LocalDateTime validarInicio(LocalDateTime inicio, int duracionMinutos) {
        if (inicio == null || !inicio.isAfter(LocalDateTime.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "fechaHora debe ser una fecha futura en America/Santiago");
        }
        if (inicio.getSecond() != 0 || inicio.getNano() != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "fechaHora debe utilizar segundos y fracciones iguales a cero");
        }
        HorarioAtencion horario = horarios.findByDiaSemanaAndActivoTrue(inicio.getDayOfWeek().getValue())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "El día no tiene atención disponible"));
        LocalTime hora = inicio.toLocalTime();
        if (hora.isBefore(horario.getHoraApertura()) || !hora.isBefore(horario.getHoraCierre())
                || java.time.Duration.between(horario.getHoraApertura(), hora).toMinutes() % INTERVALO_MINUTOS != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La hora de inicio debe estar dentro de la jornada y alineada a 15 minutos");
        }
        LocalDateTime fin = inicio.plusMinutes(duracionMinutos);
        if (!fin.toLocalDate().equals(inicio.toLocalDate()) || fin.toLocalTime().isAfter(horario.getHoraCierre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La finalización debe ser anterior o igual al cierre de atención");
        }
        return fin;
    }

    public void validarInicioSinDuracionActual(LocalDateTime inicio) {
        if (inicio != null) {
            horarios.findByDiaSemanaAndActivoTrueForUpdate(inicio.getDayOfWeek().getValue())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "El día no tiene atención disponible"));
        }
        validarInicioSinDuracion(inicio);
    }

    public void validarInicioSinDuracion(LocalDateTime inicio) {
        if (inicio == null || !inicio.isAfter(LocalDateTime.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "fechaHora debe ser una fecha futura en America/Santiago");
        }
        if (inicio.getSecond() != 0 || inicio.getNano() != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "fechaHora debe utilizar segundos y fracciones iguales a cero");
        }
        HorarioAtencion horario = horarios.findByDiaSemanaAndActivoTrue(inicio.getDayOfWeek().getValue())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "El día no tiene atención disponible"));
        LocalTime hora = inicio.toLocalTime();
        if (hora.isBefore(horario.getHoraApertura()) || !hora.isBefore(horario.getHoraCierre())
                || java.time.Duration.between(horario.getHoraApertura(), hora).toMinutes() % INTERVALO_MINUTOS != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La hora de inicio debe estar dentro de la jornada y alineada a 15 minutos");
        }
    }

    public void validarDisponibilidad(LocalDateTime inicio, LocalDateTime fin, Long excluirId) {
        if (ocupacion == null) {
            return;
        }
        HorarioAtencion horario = horarios.findByDiaSemanaAndActivoTrueForUpdate(inicio.getDayOfWeek().getValue())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "El día no tiene atención disponible"));
        if (!ocupacion.disponible(inicio, fin, excluirId, horario, true)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El horario seleccionado ya no está disponible. Seleccione otro horario.");
        }
    }

    public void validarDisponibilidadSinDuracion(LocalDateTime inicio, Long excluirId) {
        if (ocupacion == null) {
            return;
        }
        HorarioAtencion horario = horarios.findByDiaSemanaAndActivoTrueForUpdate(inicio.getDayOfWeek().getValue())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "El día no tiene atención disponible"));
        LocalDateTime cierre = inicio.toLocalDate().atTime(horario.getHoraCierre());
        if (!ocupacion.disponible(inicio, cierre, excluirId, horario, true)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El horario seleccionado ya no está disponible. Seleccione otro horario.");
        }
    }

    private List<LocalTime> calcularHoras(Servicio servicio, HorarioAtencion horario,
            LocalDate fecha, LocalDateTime ahora,
            List<cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud> ocupantes) {
        LocalTime apertura = horario.getHoraApertura();
        LocalTime cierre = horario.getHoraCierre();
        if (apertura == null || cierre == null || !apertura.isBefore(cierre)
                || servicio.getDuracionMinutos() == null || servicio.getDuracionMinutos() <= 0) {
            return List.of();
        }

        List<LocalTime> resultado = new ArrayList<>();
        for (LocalTime inicio = apertura; !inicio.isAfter(cierre); inicio = siguiente(inicio)) {
            LocalDateTime inicioFechaHora = LocalDateTime.of(fecha, inicio);
            if (fecha.equals(ahora.toLocalDate()) && !inicioFechaHora.isAfter(ahora)) {
                continue;
            }
            LocalDateTime fin = inicioFechaHora.plusMinutes(servicio.getDuracionMinutos());
            if (fin.toLocalDate().equals(fecha) && !fin.toLocalTime().isAfter(cierre)
                    && (ocupacion == null || ocupacion.disponible(ocupantes, inicioFechaHora,
                            fin, null, horario))) {
                resultado.add(inicio);
            }
            if (inicio.equals(cierre)) {
                break;
            }
        }
        return resultado;
    }

    private LocalTime siguiente(LocalTime inicio) {
        return inicio.plusMinutes(INTERVALO_MINUTOS);
    }
}
