package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.UsuarioMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.HistorialUsuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.HistorialUsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@Service
@Transactional 
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final HistorialUsuarioRepository historialUsuarioRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            HistorialUsuarioRepository historialUsuarioRepository,
            UsuarioMapper usuarioMapper,
            PasswordEncoder passwordEncoder) {

        this.usuarioRepository = usuarioRepository;
        this.historialUsuarioRepository = historialUsuarioRepository;
        this.usuarioMapper = usuarioMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UsuarioResponse> listarUsuarios() {
        List<UsuarioResponse> respuestas = new ArrayList<>();

        for (Usuario usuario : usuarioRepository.findAllByEliminadoFalse()) {
            respuestas.add(usuarioMapper.toResponse(usuario));
        }

        return respuestas;
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(Long id) {
        return usuarioMapper.toResponse(buscarUsuario(id));
    }

    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request) {

        Usuario usuario = buscarUsuario(id);

        String correo = request.getCorreo().trim().toLowerCase(Locale.ROOT);

        Usuario existente = usuarioRepository
                .findByCorreoIgnoreCase(correo)
                .orElse(null);

        if (existente != null && !existente.getId().equals(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El correo ya está registrado");
        }

        usuario.setNombre(request.getNombre().trim());
        usuario.setCorreo(correo);
        if (request.getRol() != null) {
            usuario.setRol(request.getRol());
        }

        Usuario guardado = usuarioRepository.saveAndFlush(usuario);

        return usuarioMapper.toResponse(guardado);
    }

    @Transactional
    public void desactivar(Long id, String subject) {
        if (id.toString().equals(subject)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No puedes desactivar tu propia cuenta");
        }

        Usuario usuario = buscarUsuario(id);

        usuario.setActivo(false);
        usuarioRepository.saveAndFlush(usuario);
    }

    @Transactional
    public void eliminar(Long id) {
        Usuario usuario = buscarUsuario(id);

        historialUsuarioRepository.saveAndFlush(HistorialUsuario.builder()
                .usuarioId(usuario.getId())
                .nombre(usuario.getNombre())
                .correo(usuario.getCorreo())
                .rol(usuario.getRol())
                .fechaCreacion(usuario.getFechaCreacion())
                .fechaEliminacion(LocalDateTime.now(ZoneId.of("America/Santiago")))
                .build());

        usuario.setNombre("Cuenta eliminada " + id);
        usuario.setCorreo("eliminada+" + id + "@example.invalid");
        usuario.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        usuario.setActivo(false);
        usuario.setEliminado(true);
        usuarioRepository.saveAndFlush(usuario);
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .filter(usuario -> !usuario.isEliminado())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuario no encontrado"));
    }
}