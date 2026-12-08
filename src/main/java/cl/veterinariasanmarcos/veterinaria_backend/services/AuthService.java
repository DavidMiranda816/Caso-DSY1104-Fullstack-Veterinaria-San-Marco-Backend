package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.veterinariasanmarcos.veterinaria_backend.dto.LoginRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.LoginResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AdministradorRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioAltaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioResponse;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.UsuarioMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String hashFicticio;

    public AuthService(
            UsuarioRepository usuarioRepository,
            UsuarioMapper usuarioMapper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.usuarioRepository = usuarioRepository;
        this.usuarioMapper = usuarioMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;

        this.hashFicticio = passwordEncoder.encode(
                "Comparacion-interna-sin-cuenta");
    }

    @Transactional
    public UsuarioResponse registrar(UsuarioRequest request) {
        return registrarUsuario(
                usuarioMapper.fromRequest(request),
                request.getPassword(),
                "CLIENTE");
    }

    @Transactional
    public UsuarioResponse registrarAdministrador(AdministradorRequest request) {
        return registrarUsuario(
                usuarioMapper.fromRequest(request),
                request.getPassword(),
                "ADMIN");
    }

    @Transactional
    public UsuarioResponse registrarUsuarioKaiju(UsuarioAltaRequest request) {
        return registrarUsuario(
                usuarioMapper.fromRequest(request),
                request.getPassword(),
                request.getRol().name());
    }

    private UsuarioResponse registrarUsuario(
            Usuario usuario,
            String password,
            String rol) {

        String correo = normalizarCorreo(usuario.getCorreo());

        if (usuarioRepository.existsByCorreoIgnoreCase(correo)) {
            throw new ApplicationException(
                    ApplicationException.Type.CONFLICT,
                    "El correo ya está registrado");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ApplicationException(
                    ApplicationException.Type.INVALID_INPUT,
                    "La contraseña no puede superar 72 bytes");
        }

        usuario.setNombre(usuario.getNombre().trim());
        usuario.setCorreo(correo);
        usuario.setRol(rol);
        usuario.setFechaCreacion(LocalDateTime.now());
        usuario.setActivo(true);
        usuario.setPasswordHash(
                passwordEncoder.encode(password));

        Usuario guardado = usuarioRepository.saveAndFlush(usuario);

        return usuarioMapper.toResponse(guardado);
    }

    public LoginResponse login(LoginRequest request) {
        if (request.getPassword()
                .getBytes(StandardCharsets.UTF_8).length > 72) {
            throw credencialesIncorrectas();
        }

        Usuario usuario = usuarioRepository
                .findByCorreoIgnoreCase(
                        normalizarCorreo(request.getCorreo()))
                .orElse(null);

        String hash = usuario == null
                ? hashFicticio
                : usuario.getPasswordHash();

        boolean passwordCorrecta = passwordEncoder.matches(
                request.getPassword(), hash);

        if (usuario == null
                || !passwordCorrecta
                || !Boolean.TRUE.equals(usuario.getActivo())) {

            throw credencialesIncorrectas();
        }

        return LoginResponse.builder()
                .token(jwtService.generarToken(usuario))
                .tipo("Bearer")
                .usuario(usuarioMapper.toResponse(usuario))
                .build();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerUsuarioActual(String subject) {
        Long id;
        try {
            id = Long.valueOf(subject);
        } catch (NumberFormatException exception) {
            throw sesionInvalida();
        }

        Usuario usuario = usuarioRepository.findById(id)
                .filter(cuenta -> Boolean.TRUE.equals(cuenta.getActivo()))
                .orElseThrow(this::sesionInvalida);

        return usuarioMapper.toResponse(usuario);
    }

    private String normalizarCorreo(String correo) {
        return correo.trim().toLowerCase(Locale.ROOT);
    }

    private ApplicationException sesionInvalida() {
        return new ApplicationException(
                ApplicationException.Type.UNAUTHENTICATED,
                "La sesión no es válida");
    }

    private ApplicationException credencialesIncorrectas() {
        return new ApplicationException(
                ApplicationException.Type.UNAUTHENTICATED,
                "Correo o contraseña incorrectos");
    }
}