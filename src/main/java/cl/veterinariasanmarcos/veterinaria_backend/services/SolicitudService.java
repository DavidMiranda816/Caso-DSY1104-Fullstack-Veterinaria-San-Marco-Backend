package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudResponse;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@Service
@Transactional(readOnly = true)
public class SolicitudService {
    private final SolicitudRepository solicitudes;
    private final UsuarioRepository usuarios;
    private final SolicitudMapper mapper;
    private final Clock clock;

    @Autowired
    public SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, SolicitudMapper mapper) {
        this(solicitudes, usuarios, mapper, Clock.system(ZoneId.of("America/Santiago")));
    }

    SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, SolicitudMapper mapper, Clock clock) {
        this.solicitudes = solicitudes;
        this.usuarios = usuarios;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public SolicitudResponse crear(SolicitudRequest request, Authentication authentication) {
        exigirRol(authentication, "CLIENTE");
        validarFechaFutura(request.getFechaHora());
        var cliente = usuarios.findById(idUsuario(authentication))
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión no es válida"));

        Solicitud solicitud = new Solicitud();
        solicitud.setCliente(cliente);
        solicitud.setMascota(request.getMascota().trim());
        solicitud.setMotivo(request.getMotivo().trim());
        solicitud.setFechaHora(request.getFechaHora());
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        return mapper.toResponse(solicitudes.saveAndFlush(solicitud));
    }

    public List<SolicitudResponse> listar(Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        var resultados = tieneRol(authentication, "CLIENTE")
                ? solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(idUsuario(authentication))
                : solicitudes.findAllByOrderByFechaHoraAscIdAsc();
        return resultados.stream().map(mapper::toResponse).toList();
    }

    public SolicitudResponse obtenerPorId(Long id, Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        var solicitud = tieneRol(authentication, "CLIENTE")
                ? solicitudes.findByIdAndClienteId(id, idUsuario(authentication)).orElseThrow(this::noEncontrada)
                : buscar(id);
        return mapper.toResponse(solicitud);
    }

    @Transactional
    public SolicitudResponse cambiarEstado(Long id, SolicitudEstadoRequest request, Authentication authentication) {
        exigirRol(authentication, "RECEPCIONISTA", "ADMIN");
        if (request.getEstado() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estado es obligatorio");
        }
        if (request.getEstado() == EstadoSolicitud.REPROGRAMADA) {
            validarFechaFutura(request.getFechaHora());
        } else if (request.getFechaHora() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fechaHora solo se admite al reprogramar");
        }

        Solicitud solicitud = buscar(id);
        if (!solicitud.getEstado().permite(request.getEstado())) {
            String mensaje = request.getEstado() == EstadoSolicitud.COMPLETADA
                    ? "La solicitud solo puede completarse cuando está CONFIRMADA"
                    : "No se permite cambiar de " + solicitud.getEstado() + " a " + request.getEstado();
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
        }
        if (request.getEstado() == EstadoSolicitud.REPROGRAMADA) {
            solicitud.setFechaHora(request.getFechaHora());
        }
        solicitud.setEstado(request.getEstado());
        return mapper.toResponse(solicitudes.saveAndFlush(solicitud));
    }

    @Transactional
    public void eliminar(Long id, Authentication authentication) {
        exigirRol(authentication, "ADMIN");
        solicitudes.delete(buscar(id));
        solicitudes.flush();
    }

    private Solicitud buscar(Long id) {
        return solicitudes.findById(id).orElseThrow(this::noEncontrada);
    }

    private ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada");
    }

    private void validarFechaFutura(LocalDateTime fechaHora) {
        if (fechaHora == null || !fechaHora.isAfter(LocalDateTime.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fechaHora debe ser una fecha futura en America/Santiago");
        }
    }

    private Long idUsuario(Authentication authentication) {
        try {
            return Long.valueOf(authentication.getName());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión no es válida");
        }
    }

    private void exigirRol(Authentication authentication, String... roles) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Debes iniciar sesión");
        }
        if (Arrays.stream(roles).noneMatch(rol -> tieneRol(authentication, rol))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permisos para esta operación");
        }
    }

    private boolean tieneRol(Authentication authentication, String rol) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + rol));
    }
}
