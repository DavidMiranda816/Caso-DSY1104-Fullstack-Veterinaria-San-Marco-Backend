package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.EspecieMascotaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.MascotaMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieMascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@Service
@Transactional
public class MascotaService {
    private final MascotaRepository mascotas;
    private final EspecieMascotaRepository especies;
    private final UsuarioRepository usuarios;
    private final MascotaMapper mapper;
    private final ObjectProvider<AgendaBloqueoService> agendaBloqueo;

    MascotaService(MascotaRepository mascotas, EspecieMascotaRepository especies,
            UsuarioRepository usuarios, MascotaMapper mapper) {
        this(mascotas, especies, usuarios, mapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public MascotaService(MascotaRepository mascotas, EspecieMascotaRepository especies,
            UsuarioRepository usuarios, MascotaMapper mapper, ObjectProvider<AgendaBloqueoService> agendaBloqueo) {
        this.mascotas = mascotas;
        this.especies = especies;
        this.usuarios = usuarios;
        this.mapper = mapper;
        this.agendaBloqueo = agendaBloqueo;
    }

    @Transactional(readOnly = true)
    public List<MascotaResponse> listar(Authentication authentication, boolean activos) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        List<Mascota> resultados;
        if (tieneRol(authentication, "CLIENTE")) {
            resultados = mascotas.findAllByPropietarioIdAndActivoTrueOrderByNombreAscIdAsc(idUsuario(authentication));
        } else if (activos) {
            resultados = mascotas.findAllByActivoTrueOrderByNombreAscIdAsc();
        } else {
            resultados = mascotas.findAllByOrderByNombreAscIdAsc();
        }
        return resultados.stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public MascotaResponse obtener(Long id, Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        Mascota mascota = tieneRol(authentication, "CLIENTE")
                ? mascotas.findByIdAndPropietarioId(id, idUsuario(authentication)).orElseThrow(this::noEncontrada)
                : mascotas.findById(id).orElseThrow(this::noEncontrada);
        return mapper.toResponse(mascota);
    }

    public List<EspecieMascotaResponse> listarEspecies(Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        return mapper.toEspecieResponses(especies.findAllByOrderByCodigoAsc());
    }

    public MascotaResponse crear(MascotaRequest request, Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        Usuario propietario = resolverPropietario(request.getPropietarioId(), authentication);
        return guardar(new Mascota(), request, propietario);
    }

    public MascotaResponse actualizar(Long id, MascotaUpdateRequest request, Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "RECEPCIONISTA", "ADMIN");
        adquirirBloqueo();
        Mascota mascota = tieneRol(authentication, "CLIENTE")
                ? (bloqueoConfigurado() ? mascotas.findByIdAndPropietarioIdForUpdate(id, idUsuario(authentication))
                        : mascotas.findByIdAndPropietarioId(id, idUsuario(authentication))).orElseThrow(this::noEncontrada)
                : (bloqueoConfigurado() ? mascotas.findByIdForUpdate(id) : mascotas.findById(id))
                        .orElseThrow(this::noEncontrada);
        if (!Boolean.TRUE.equals(mascota.getActivo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede actualizar una mascota inactiva");
        }
        if (!request.getVersion().equals(mascota.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Los datos fueron modificados. Actualiza la mascota e intenta nuevamente");
        }
        return guardarActualizacion(mascota, request);
    }

    public void desactivar(Long id, Authentication authentication) {
        exigirRol(authentication, "CLIENTE", "ADMIN");
        adquirirBloqueo();
        Mascota mascota = tieneRol(authentication, "CLIENTE")
                ? mascotas.findByIdAndPropietarioId(id, idUsuario(authentication)).orElseThrow(this::noEncontrada)
                : mascotas.findById(id).orElseThrow(this::noEncontrada);
        if (!Boolean.TRUE.equals(mascota.getActivo())) {
            return;
        }
        mascota.setActivo(false);
        mascotas.saveAndFlush(mascota);
    }

    private MascotaResponse guardarActualizacion(Mascota mascota, MascotaUpdateRequest request) {
        if (request.getFechaNacimiento() != null && request.getFechaNacimiento().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fechaNacimiento no puede ser futura");
        }
        String especieCodigo = request.getEspecie().trim().toUpperCase(Locale.ROOT);
        EspecieMascota especie = especies.findByCodigo(especieCodigo).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Especie de mascota no encontrada"));
        String microchip = normalizarMicrochip(request.getNumeroMicrochip());
        if (microchip != null && mascotas.existsByNumeroMicrochipAndIdNot(microchip, mascota.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El número de microchip ya está registrado");
        }
        mascota.setNombre(request.getNombre().trim());
        mascota.setEspecie(especie);
        mascota.setRaza(request.getRaza() == null || request.getRaza().isBlank() ? null : request.getRaza().trim());
        mascota.setSexo(request.getSexo() == null ? SexoMascota.DESCONOCIDO : request.getSexo());
        mascota.setFechaNacimiento(request.getFechaNacimiento());
        mascota.setPesoKg(request.getPesoKg());
        mascota.setNumeroMicrochip(microchip);
        return mapper.toResponse(mascotas.saveAndFlush(mascota));
    }

    private MascotaResponse guardar(Mascota mascota, MascotaRequest request, Usuario propietario) {
        if (request.getFechaNacimiento() != null && request.getFechaNacimiento().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fechaNacimiento no puede ser futura");
        }
        String especieCodigo = request.getEspecie().trim().toUpperCase(Locale.ROOT);
        EspecieMascota especie = especies.findByCodigo(especieCodigo).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Especie de mascota no encontrada"));
        String microchip = normalizarMicrochip(request.getNumeroMicrochip());
        boolean duplicado = microchip != null && (mascota.getId() == null
                ? mascotas.existsByNumeroMicrochip(microchip)
                : mascotas.existsByNumeroMicrochipAndIdNot(microchip, mascota.getId()));
        if (duplicado) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El número de microchip ya está registrado");
        }
        mascota.setPropietario(propietario);
        mascota.setNombre(request.getNombre().trim());
        mascota.setEspecie(especie);
        mascota.setRaza(request.getRaza() == null || request.getRaza().isBlank() ? null : request.getRaza().trim());
        mascota.setSexo(request.getSexo() == null ? SexoMascota.DESCONOCIDO : request.getSexo());
        mascota.setFechaNacimiento(request.getFechaNacimiento());
        mascota.setPesoKg(request.getPesoKg());
        mascota.setNumeroMicrochip(microchip);
        if (mascota.getActivo() == null) {
            mascota.setActivo(true);
        }
        return mapper.toResponse(mascotas.saveAndFlush(mascota));
    }

    private Usuario resolverPropietario(Long propietarioId, Authentication authentication) {
        Long autenticado = idUsuario(authentication);
        if (tieneRol(authentication, "CLIENTE")) {
            if (propietarioId != null && !propietarioId.equals(autenticado)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede asignar otro propietario");
            }
            return usuarios.findById(autenticado).filter(this::clienteActivo).orElseThrow(this::usuarioNoValido);
        }
        if (propietarioId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "propietarioId es obligatorio para este rol");
        }
        return usuarios.findById(propietarioId).filter(this::clienteActivo).orElseThrow(this::usuarioNoValido);
    }

    private boolean clienteActivo(Usuario usuario) {
        return Boolean.TRUE.equals(usuario.getActivo()) && "CLIENTE".equals(usuario.getRol());
    }

    private String normalizarMicrochip(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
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

    private ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Mascota no encontrada");
    }

    private ResponseStatusException usuarioNoValido() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "El propietario debe ser un CLIENTE activo");
    }

    private void adquirirBloqueo() {
        if (agendaBloqueo != null) {
            agendaBloqueo.getObject().adquirir();
        }
    }

    private boolean bloqueoConfigurado() {
        return agendaBloqueo != null;
    }
}
