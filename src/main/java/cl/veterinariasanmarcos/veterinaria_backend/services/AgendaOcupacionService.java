package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;

import cl.veterinariasanmarcos.veterinaria_backend.model.HorarioAtencion;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;

@Service
public class AgendaOcupacionService {
    private final SolicitudRepository solicitudes;

    public AgendaOcupacionService(SolicitudRepository solicitudes) {
        this.solicitudes = solicitudes;
    }

    public boolean disponible(LocalDateTime inicio, LocalDateTime fin, Long excluirId,
            HorarioAtencion horario, boolean bloquearLectura) {
        return disponible(ocupantesDia(inicio.toLocalDate(), bloquearLectura), inicio, fin, excluirId, horario);
    }

    public List<Solicitud> ocupantesDia(LocalDate fecha, boolean bloquearLectura) {
        return bloquearLectura
                ? solicitudes.findOcupantesDelDiaForUpdate(fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay())
                : solicitudes.findOcupantesDelDia(fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay());
    }

    public boolean disponible(List<Solicitud> existentes, LocalDateTime inicio, LocalDateTime fin,
            Long excluirId, HorarioAtencion horario) {
        if (existentes == null) {
            existentes = List.of();
        }
        if (diaHistoricoAnomalo(existentes, horario)) {
            return false;
        }
        return existentes.stream()
                .filter(solicitud -> excluirId == null || !excluirId.equals(solicitud.getId()))
                .noneMatch(solicitud -> superpone(solicitud, inicio, fin, horario));
    }

    public boolean disponibleParaServicio(LocalDateTime inicio, int duracion, HorarioAtencion horario,
            boolean bloquearLectura) {
        return disponible(inicio, inicio.plusMinutes(duracion), null, horario, bloquearLectura);
    }

    private boolean superpone(Solicitud solicitud, LocalDateTime candidatoInicio,
            LocalDateTime candidatoFin, HorarioAtencion horario) {
        LocalDateTime inicioExistente = solicitud.getFechaHora();
        LocalDateTime finExistente = solicitud.getFechaHoraFin();
        if (finExistente == null) {
            finExistente = cierreDelDia(candidatoInicio.toLocalDate(), horario);
            if (inicioExistente.isBefore(horario.getHoraApertura().atDate(candidatoInicio.toLocalDate()))) {
                inicioExistente = horario.getHoraApertura().atDate(candidatoInicio.toLocalDate());
            }
        }
        return inicioExistente.isBefore(candidatoFin) && finExistente.isAfter(candidatoInicio);
    }

    private boolean diaHistoricoAnomalo(List<Solicitud> existentes, HorarioAtencion horario) {
        LocalDate fecha = existentes.isEmpty() ? null : existentes.get(0).getFechaHora().toLocalDate();
        if (fecha == null || horario == null || horario.getHoraApertura() == null || horario.getHoraCierre() == null) {
            return false;
        }
        LocalDateTime apertura = fecha.atTime(horario.getHoraApertura());
        LocalDateTime cierre = fecha.atTime(horario.getHoraCierre());
        return existentes.stream().filter(s -> s.getFechaHoraFin() == null)
                .anyMatch(s -> !s.getFechaHora().isBefore(cierre)
                        || s.getFechaHora().isBefore(apertura));
    }

    private LocalDateTime cierreDelDia(LocalDate fecha, HorarioAtencion horario) {
        LocalTime cierre = horario == null ? null : horario.getHoraCierre();
        return cierre == null ? fecha.plusDays(1).atStartOfDay() : fecha.atTime(cierre);
    }
}
