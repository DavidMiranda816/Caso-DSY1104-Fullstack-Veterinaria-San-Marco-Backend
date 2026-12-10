package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.AvisoVacunacionResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.EstadoAvisoVacunacion;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.VacunaAdministrada;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.VacunaAdministradaRepository;

@Service
public class AvisoVacunacionService {
    static final ZoneId ZONA_HORARIA = ZoneId.of("America/Santiago");
    static final int PLAZO_PROXIMA_DIAS = 30;

    private final VacunaAdministradaRepository vacunas;
    private final UsuarioRepository usuarios;
    private final Clock clock;

    @Autowired
    public AvisoVacunacionService(VacunaAdministradaRepository vacunas, UsuarioRepository usuarios) {
        this(vacunas, usuarios, Clock.system(ZONA_HORARIA));
    }

    AvisoVacunacionService(VacunaAdministradaRepository vacunas, UsuarioRepository usuarios, Clock clock) {
        this.vacunas = vacunas;
        this.usuarios = usuarios;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AvisoVacunacionResponse> listar(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ApplicationException(ApplicationException.Type.UNAUTHENTICATED, "Debes iniciar sesión");
        }
        boolean cliente = tieneRol(authentication, "CLIENTE");
        if (!cliente && !tieneRol(authentication, "ADMIN")
                && !tieneRol(authentication, "RECEPCIONISTA")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permisos para esta operación");
        }
        Long actorId;
        try {
            actorId = Long.valueOf(authentication.getName());
        } catch (RuntimeException exception) {
            throw new ApplicationException(ApplicationException.Type.UNAUTHENTICATED, "La sesión no es válida");
        }
        Usuario actor = usuarios.findById(actorId)
                .filter(u -> Boolean.TRUE.equals(u.getActivo()) && !u.isEliminado())
                .orElseThrow(() -> new ApplicationException(
                        ApplicationException.Type.UNAUTHENTICATED, "La sesión no es válida"));
        Long propietarioId = cliente ? actor.getId() : null;
        List<VacunaAdministrada> candidatas = vacunas.findCandidatasAviso(propietarioId);
        LocalDate hoy = LocalDate.now(clock.withZone(ZONA_HORARIA));

        return candidatas.stream()
                .filter(v -> v.isVigente() && v.getFechaAnulacion() == null)
                .filter(v -> Boolean.TRUE.equals(v.getAtencion().getMascota().getActivo()))
                .filter(v -> Boolean.TRUE.equals(v.getAtencion().getMascota().getPropietario().getActivo())
                        && !v.getAtencion().getMascota().getPropietario().isEliminado())
                .filter(v -> !cliente || actorId.equals(v.getAtencion().getMascota().getPropietario().getId()))
                .filter(v -> v.getProximaDosis() != null)
                .filter(v -> !sustituida(v, candidatas))
                .map(v -> convertir(v, hoy))
                .sorted(Comparator.comparing(AvisoVacunacionResponse::proximaDosis)
                        .thenComparing(AvisoVacunacionResponse::mascotaId)
                        .thenComparing(AvisoVacunacionResponse::vacunaId))
                .toList();
    }

    // Solo un codigo historico identico y no vacio constituye evidencia de la misma serie.
    // Nombres parecidos, codigos ausentes y dosis del mismo dia no se equiparan.
    private boolean sustituida(VacunaAdministrada anterior, List<VacunaAdministrada> candidatas) {
        String codigo = anterior.getCodigoHistorico();
        return codigo != null && !codigo.isBlank() && candidatas.stream().anyMatch(posterior ->
                posterior != anterior
                        && posterior.isVigente() && posterior.getFechaAnulacion() == null
                        && posterior.getAtencion().getMascota().getId()
                                .equals(anterior.getAtencion().getMascota().getId())
                        && codigo.equals(posterior.getCodigoHistorico())
                        && posterior.getFechaAdministracion().isAfter(anterior.getFechaAdministracion()));
    }

    private AvisoVacunacionResponse convertir(VacunaAdministrada vacuna, LocalDate hoy) {
        long dias = ChronoUnit.DAYS.between(hoy, vacuna.getProximaDosis());
        EstadoAvisoVacunacion estado = dias < 0 ? EstadoAvisoVacunacion.VENCIDA
                : dias == 0 ? EstadoAvisoVacunacion.VENCE_HOY
                : dias <= PLAZO_PROXIMA_DIAS ? EstadoAvisoVacunacion.PROXIMA
                : EstadoAvisoVacunacion.PROGRAMADA;
        return new AvisoVacunacionResponse(
                vacuna.getAtencion().getMascota().getId(),
                vacuna.getAtencion().getMascota().getNombre(),
                vacuna.getId(), vacuna.getNombreHistorico(), vacuna.getFechaAdministracion(),
                vacuna.getProximaDosis(), dias, estado);
    }

    private boolean tieneRol(Authentication authentication, String rol) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + rol));
    }
}
