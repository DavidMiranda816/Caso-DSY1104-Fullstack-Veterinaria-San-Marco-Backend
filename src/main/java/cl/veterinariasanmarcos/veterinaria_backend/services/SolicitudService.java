package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudResponse;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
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
        this(solicitudes, usuarios, mapper, Clock.systemDefaultZone());
    }

    SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, SolicitudMapper mapper, Clock clock) {
        this.solicitudes = solicitudes;
        this.usuarios = usuarios;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public SolicitudResponse crear(SolicitudRequest request, Long clienteId) {
        validarFechaFutura(request.getFechaHora());
        var cliente = usuarios.findById(clienteId)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                .orElseThrow(() -> new ApplicationException(
                        ApplicationException.Type.UNAUTHENTICATED,
                        "La sesión no es válida"));

        Solicitud solicitud = new Solicitud();
        solicitud.setCliente(cliente);
        solicitud.setMascota(request.getMascota().trim());
        solicitud.setMotivo(request.getMotivo().trim());
        solicitud.setFechaHora(request.getFechaHora());
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        return mapper.toResponse(solicitudes.saveAndFlush(solicitud));
    }

    public List<SolicitudResponse> listarPorCliente(Long clienteId) {
        return solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(clienteId)
                .stream().map(mapper::toResponse).toList();
    }

    public List<SolicitudResponse> listarTodas() {
        return solicitudes.findAllByOrderByFechaHoraAscIdAsc()
                .stream().map(mapper::toResponse).toList();
    }

    public SolicitudResponse obtenerPorIdDeCliente(Long id, Long clienteId) {
        Solicitud solicitud = solicitudes.findByIdAndClienteId(id, clienteId)
                .orElseThrow(this::noEncontrada);
        return mapper.toResponse(solicitud);
    }

    public SolicitudResponse obtenerPorId(Long id) {
        return mapper.toResponse(buscar(id));
    }

    @Transactional
    public SolicitudResponse cambiarEstado(Long id, SolicitudEstadoRequest request) {
        if (request.getEstado() == null) {
            throw new ApplicationException(
                    ApplicationException.Type.INVALID_INPUT,
                    "El estado es obligatorio");
        }
        if (request.getEstado() == EstadoSolicitud.REPROGRAMADA) {
            validarFechaFutura(request.getFechaHora());
        } else if (request.getFechaHora() != null) {
            throw new ApplicationException(
                    ApplicationException.Type.INVALID_INPUT,
                    "fechaHora solo se admite al reprogramar");
        }

        Solicitud solicitud = buscar(id);
        if (!solicitud.getEstado().permite(request.getEstado())) {
            String mensaje = request.getEstado() == EstadoSolicitud.COMPLETADA
                    ? "La solicitud solo puede completarse cuando está CONFIRMADA"
                    : "No se permite cambiar de " + solicitud.getEstado() + " a " + request.getEstado();
            throw new ApplicationException(ApplicationException.Type.CONFLICT, mensaje);
        }
        if (request.getEstado() == EstadoSolicitud.REPROGRAMADA) {
            solicitud.setFechaHora(request.getFechaHora());
        }
        solicitud.setEstado(request.getEstado());
        return mapper.toResponse(solicitudes.saveAndFlush(solicitud));
    }

    @Transactional
    public void eliminar(Long id) {
        solicitudes.delete(buscar(id));
        solicitudes.flush();
    }

    private Solicitud buscar(Long id) {
        return solicitudes.findById(id).orElseThrow(this::noEncontrada);
    }

    private ApplicationException noEncontrada() {
        return new ApplicationException(
                ApplicationException.Type.NOT_FOUND,
                "Solicitud no encontrada");
    }

    private void validarFechaFutura(LocalDateTime fechaHora) {
        if (fechaHora == null || !fechaHora.isAfter(LocalDateTime.now(clock))) {
            throw new ApplicationException(
                    ApplicationException.Type.INVALID_INPUT,
                    "fechaHora debe ser una fecha futura en la zona horaria del servidor");
        }
    }
}
