package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudEstadoRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudResponse;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@Service
@Transactional(readOnly = true)
public class SolicitudService {
    private final SolicitudRepository solicitudes;
    private final UsuarioRepository usuarios;
    private final MascotaRepository mascotas;
    private final ServicioRepository servicios;
    private final SolicitudMapper mapper;
    private final DisponibilidadService disponibilidad;
    private final ServicioCompatibilidadService compatibilidad;
    private final ObjectProvider<AgendaBloqueoService> agendaBloqueo;
    private final Clock clock;

    SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, MascotaRepository mascotas,
            ServicioRepository servicios, SolicitudMapper mapper, DisponibilidadService disponibilidad,
            ServicioCompatibilidadService compatibilidad) {
        this(solicitudes, usuarios, mascotas, servicios, mapper, disponibilidad, compatibilidad,
                null, Clock.system(ZoneId.of("America/Santiago")));
    }

    SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, SolicitudMapper mapper, Clock clock) {
        this(solicitudes, usuarios, null, null, mapper, null, null, null, clock);
    }

    SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, MascotaRepository mascotas,
            ServicioRepository servicios, SolicitudMapper mapper, DisponibilidadService disponibilidad,
            ServicioCompatibilidadService compatibilidad, Clock clock) {
        this(solicitudes, usuarios, mascotas, servicios, mapper, disponibilidad, compatibilidad, null, clock);
    }

    SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, MascotaRepository mascotas,
            ServicioRepository servicios, SolicitudMapper mapper, DisponibilidadService disponibilidad,
            ServicioCompatibilidadService compatibilidad, ObjectProvider<AgendaBloqueoService> agendaBloqueo,
            Clock clock) {
        this.solicitudes = solicitudes;
        this.usuarios = usuarios;
        this.mascotas = mascotas;
        this.servicios = servicios;
        this.mapper = mapper;
        this.disponibilidad = disponibilidad;
        this.compatibilidad = compatibilidad;
        this.agendaBloqueo = agendaBloqueo;
        this.clock = clock;
    }

    @Autowired
    public SolicitudService(SolicitudRepository solicitudes, UsuarioRepository usuarios, MascotaRepository mascotas,
            ServicioRepository servicios, SolicitudMapper mapper, DisponibilidadService disponibilidad,
            ServicioCompatibilidadService compatibilidad, ObjectProvider<AgendaBloqueoService> agendaBloqueo) {
        this(solicitudes, usuarios, mascotas, servicios, mapper, disponibilidad, compatibilidad,
                agendaBloqueo, Clock.system(ZoneId.of("America/Santiago")));
    }

    @Transactional
    public SolicitudResponse crear(SolicitudRequest request, Long clienteId) {
        adquirirBloqueo();
        validarFechaFutura(request.getFechaHora());
        var cliente = usuarios.findById(clienteId)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()) && "CLIENTE".equals(usuario.getRol()))
                .orElseThrow(() -> new ApplicationException(ApplicationException.Type.UNAUTHENTICATED,
                        "La sesión no es válida"));
        verificarDependenciasReserva();
        var mascota = (bloqueoConfigurado()
                ? mascotas.findByIdAndPropietarioIdForUpdate(request.getMascotaId(), cliente.getId())
                : mascotas.findByIdAndPropietarioId(request.getMascotaId(), cliente.getId()))
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .orElseThrow(() -> new ApplicationException(ApplicationException.Type.NOT_FOUND,
                        "Mascota no encontrada"));
        var servicio = (bloqueoConfigurado()
                ? servicios.findByIdAndActivoTrueForUpdate(request.getServicioId())
                : servicios.findByIdAndActivoTrue(request.getServicioId()))
                .orElseThrow(() -> new ApplicationException(ApplicationException.Type.NOT_FOUND,
                        "Servicio no encontrado"));
        if (Boolean.TRUE.equals(servicio.getRequiereCoordinacion())) {
            throw new ApplicationException(ApplicationException.Type.CONFLICT,
                    "El servicio requiere coordinación directa con recepción");
        }
        compatibilidad.validar(mascota, servicio);
        LocalDateTime fechaFin = bloqueoConfigurado()
                ? disponibilidad.validarInicioActual(request.getFechaHora(), servicio.getDuracionMinutos())
                : disponibilidad.validarInicio(request.getFechaHora(), servicio.getDuracionMinutos());
        disponibilidad.validarDisponibilidad(request.getFechaHora(), fechaFin, null);

        Solicitud solicitud = new Solicitud();
        solicitud.setCliente(cliente);
        solicitud.setMascotaRelacionada(mascota);
        solicitud.setMascota(mascota.getNombre());
        solicitud.setServicio(servicio);
        solicitud.setServicioNombreHistorico(servicio.getNombre());
        solicitud.setPrecioHistorico(servicio.getPrecio());
        solicitud.setDuracionReservadaMinutos(servicio.getDuracionMinutos());
        solicitud.setMotivo(request.getMotivo().trim());
        solicitud.setFechaHora(request.getFechaHora());
        solicitud.setFechaHoraFin(fechaFin);
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        return mapper.toResponse(solicitudes.saveAndFlush(solicitud));
    }

    @Transactional
    public SolicitudResponse crear(SolicitudRequest request, Authentication authentication) {
        exigirRol(authentication, "CLIENTE");
        return crear(request, idUsuario(authentication));
    }

    public List<SolicitudResponse> listarPorCliente(Long clienteId) {
        return solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(clienteId).stream()
                .map(mapper::toResponse).toList();
    }

    public List<SolicitudResponse> listarTodas() {
        return solicitudes.findAllByOrderByFechaHoraAscIdAsc().stream().map(mapper::toResponse).toList();
    }

    public List<SolicitudResponse> listar(Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        return tieneRol(authentication, "CLIENTE")
                ? listarPorCliente(idUsuario(authentication)) : listarTodas();
    }

    public SolicitudResponse obtenerPorIdDeCliente(Long id, Long clienteId) {
        return mapper.toResponse(solicitudes.findByIdAndClienteId(id, clienteId).orElseThrow(this::noEncontrada));
    }

    public SolicitudResponse obtenerPorId(Long id) {
        return mapper.toResponse(buscar(id));
    }

    public SolicitudResponse obtenerPorId(Long id, Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        return tieneRol(authentication, "CLIENTE")
                ? obtenerPorIdDeCliente(id, idUsuario(authentication)) : obtenerPorId(id);
    }

    @Transactional
    public SolicitudResponse cambiarEstado(Long id, SolicitudEstadoRequest request) {
        validarPayloadEstado(request);
        adquirirBloqueo();
        Solicitud solicitud = buscarParaEscritura(id);
        if (request.getEstado() == EstadoSolicitud.CANCELADA) {
            return mapper.toResponse(cancelar(solicitud));
        }
        if (!solicitud.getEstado().permite(request.getEstado())) {
            String mensaje = request.getEstado() == EstadoSolicitud.COMPLETADA
                    ? "La solicitud solo puede completarse cuando está CONFIRMADA"
                    : "No se permite cambiar de " + solicitud.getEstado() + " a " + request.getEstado();
            throw new ApplicationException(ApplicationException.Type.CONFLICT, mensaje);
        }
        if (request.getEstado() == EstadoSolicitud.REPROGRAMADA) {
            if (solicitud.getDuracionReservadaMinutos() != null && disponibilidad != null) {
                LocalDateTime nuevaFechaHoraFin = bloqueoConfigurado()
                        ? disponibilidad.validarInicioActual(request.getFechaHora(), solicitud.getDuracionReservadaMinutos())
                        : disponibilidad.validarInicio(request.getFechaHora(), solicitud.getDuracionReservadaMinutos());
                disponibilidad.validarDisponibilidad(request.getFechaHora(), nuevaFechaHoraFin, id);
                solicitud.setFechaHoraFin(nuevaFechaHoraFin);
            } else if (disponibilidad != null) {
                if (bloqueoConfigurado()) {
                    disponibilidad.validarInicioSinDuracionActual(request.getFechaHora());
                } else {
                    disponibilidad.validarInicioSinDuracion(request.getFechaHora());
                }
                disponibilidad.validarDisponibilidadSinDuracion(request.getFechaHora(), id);
            }
            solicitud.setFechaHora(request.getFechaHora());
        }
        solicitud.setEstado(request.getEstado());
        return mapper.toResponse(solicitudes.saveAndFlush(solicitud));
    }

    @Transactional
    public SolicitudResponse cambiarEstado(Long id, SolicitudEstadoRequest request, Authentication authentication) {
        exigirRol(authentication, "RECEPCIONISTA", "ADMIN");
        return cambiarEstado(id, request);
    }

    @Transactional
    public void eliminar(Long id) {
        adquirirBloqueo();
        cancelar(buscarParaEscritura(id));
    }

    @Transactional
    public void eliminar(Long id, Authentication authentication) {
        exigirRol(authentication, "ADMIN");
        eliminar(id);
    }

    private Solicitud cancelar(Solicitud solicitud) {
        if (solicitud.getEstado() == EstadoSolicitud.CANCELADA) {
            return solicitud;
        }
        if (!solicitud.getEstado().permite(EstadoSolicitud.CANCELADA)) {
            throw new ApplicationException(ApplicationException.Type.CONFLICT,
                    "No se puede cancelar una solicitud en estado " + solicitud.getEstado());
        }
        solicitud.setEstado(EstadoSolicitud.CANCELADA);
        return solicitudes.saveAndFlush(solicitud);
    }

    private Solicitud buscarParaEscritura(Long id) {
        return (bloqueoConfigurado() ? solicitudes.findByIdForUpdate(id) : solicitudes.findById(id))
                .orElseThrow(this::noEncontrada);
    }

    private Solicitud buscar(Long id) {
        return solicitudes.findById(id).orElseThrow(this::noEncontrada);
    }

    private void adquirirBloqueo() {
        if (agendaBloqueo != null) {
            agendaBloqueo.getObject().adquirir();
        }
    }

    private boolean bloqueoConfigurado() {
        return agendaBloqueo != null;
    }

    private void verificarDependenciasReserva() {
        if (mascotas == null || servicios == null || disponibilidad == null || compatibilidad == null) {
            throw new IllegalStateException("Las dependencias de reservas no están configuradas");
        }
    }

    private void validarPayloadEstado(SolicitudEstadoRequest request) {
        if (request == null || request.getEstado() == null) {
            throw new ApplicationException(ApplicationException.Type.INVALID_INPUT, "El estado es obligatorio");
        }
        if (request.getEstado() == EstadoSolicitud.REPROGRAMADA) {
            validarFechaFutura(request.getFechaHora());
        } else if (request.getFechaHora() != null) {
            throw new ApplicationException(ApplicationException.Type.INVALID_INPUT,
                    "fechaHora solo se admite al reprogramar");
        }
    }

    private ApplicationException noEncontrada() {
        return new ApplicationException(ApplicationException.Type.NOT_FOUND, "Solicitud no encontrada");
    }

    private void validarFechaFutura(LocalDateTime fechaHora) {
        if (fechaHora == null || !fechaHora.isAfter(LocalDateTime.now(clock))) {
            throw new ApplicationException(ApplicationException.Type.INVALID_INPUT,
                    "fechaHora debe ser una fecha futura en America/Santiago");
        }
    }

    private Long idUsuario(Authentication authentication) {
        try {
            return Long.valueOf(authentication.getName());
        } catch (RuntimeException exception) {
            throw new ApplicationException(ApplicationException.Type.UNAUTHENTICATED,
                    "La sesión no es válida");
        }
    }

    private void exigirRol(Authentication authentication, String... roles) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ApplicationException(ApplicationException.Type.UNAUTHENTICATED,
                    "Debes iniciar sesión");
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
