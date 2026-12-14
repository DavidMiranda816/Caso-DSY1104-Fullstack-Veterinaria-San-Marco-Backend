package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import cl.veterinariasanmarcos.veterinaria_backend.config.SecurityConfig;
import cl.veterinariasanmarcos.veterinaria_backend.dto.LoginRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.UsuarioMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.HistorialUsuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.HistorialUsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private HistorialUsuarioRepository historialUsuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        usuarioService = new UsuarioService(
                usuarioRepository,
                historialUsuarioRepository,
                new UsuarioMapper(),
                passwordEncoder);
    }

    @Test
    void obtenerPorIdEntregaElDtoSeguroDelUsuario() {
        Usuario usuario = Usuario.builder()
                .id(17L)
                .nombre("Admin")
                .correo("admin@example.com")
                .passwordHash("hash-privado")
                .rol("ADMIN")
                .activo(true)
                .fechaCreacion(LocalDateTime.parse("2026-01-02T03:04:05"))
                .build();
        when(usuarioRepository.findById(17L)).thenReturn(Optional.of(usuario));

        UsuarioResponse response = usuarioService.obtenerPorId(17L);

        assertEquals(17L, response.getId());
        assertEquals("Admin", response.getNombre());
        assertEquals("admin@example.com", response.getCorreo());
        assertEquals("ADMIN", response.getRol());
        assertEquals(true, response.getActivo());
        assertEquals(usuario.getFechaCreacion(), response.getFechaCreacion());
    }

    @Test
    void obtenerPorIdInexistenteEntrega404() {
        when(usuarioRepository.findById(404L)).thenReturn(Optional.empty());

        ApplicationException exception = assertThrows(
                ApplicationException.class,
                () -> usuarioService.obtenerPorId(404L));

        assertEquals(ApplicationException.Type.NOT_FOUND, exception.getType());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VENDEDOR", "ENCARGADO", "CLIENTE", "RECEPCIONISTA"})
    void actualizarGuardaRolYElSiguienteLoginLoIncluyeEnElPerfilYJwt(String rol) {
        String correo = "usuario@example.com";
        String entrada = UUID.randomUUID().toString();
        String hashSimulado = UUID.randomUUID().toString();
        Usuario usuario = Usuario.builder()
                .id(17L)
                .nombre("Usuario")
                .correo(correo)
                .rol("ADMIN".equals(rol) ? "VENDEDOR" : "ADMIN")
                .activo(true)
                .passwordHash(hashSimulado)
                .build();
        when(usuarioRepository.findById(17L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByCorreoIgnoreCase(correo)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.saveAndFlush(any(Usuario.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.matches(entrada, hashSimulado)).thenReturn(true);
        var seguridad = new SecurityConfig();
        var clave = new SecretKeySpec(SecureRandom.getSeed(32), "HmacSHA256");
        var authService = new AuthService(usuarioRepository, new UsuarioMapper(), passwordEncoder,
                new JwtService(seguridad.jwtEncoder(clave), "test-usuarios", 3600));

        UsuarioUpdateRequest request = new UsuarioUpdateRequest();
        request.setNombre("  Usuario actualizado  ");
        request.setCorreo("USUARIO@example.com");
        request.setRol(rol);

        UsuarioResponse response = usuarioService.actualizar(17L, request);

        var guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        assertEquals(rol, guardado.getValue().getRol());
        assertEquals("Usuario actualizado", response.getNombre());
        assertEquals(correo, response.getCorreo());
        assertEquals(rol, response.getRol());

        var login = new LoginRequest();
        login.setCorreo(correo);
        login.setPassword(entrada);
        var sesion = authService.login(login);
        var jwt = seguridad.jwtDecoder(clave, "test-usuarios").decode(sesion.getToken());

        assertEquals(rol, sesion.getUsuario().getRol());
        assertEquals(List.of(rol), jwt.getClaimAsStringList("roles"));
    }

    @Test
    void actualizarSinRolConservaElRolActual() {
        Usuario usuario = Usuario.builder()
                .id(17L)
                .nombre("Usuario")
                .correo("usuario@example.com")
                .rol("VENDEDOR")
                .activo(true)
                .build();
        when(usuarioRepository.findById(17L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByCorreoIgnoreCase("usuario@example.com"))
                .thenReturn(Optional.empty());
        when(usuarioRepository.saveAndFlush(any(Usuario.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioUpdateRequest request = new UsuarioUpdateRequest();
        request.setNombre("Usuario actualizado");
        request.setCorreo("usuario@example.com");

        UsuarioResponse response = usuarioService.actualizar(17L, request);

        assertEquals("VENDEDOR", response.getRol());
        verify(usuarioRepository).saveAndFlush(usuario);
    }

    @Test
    void actualizarConCorreoDeOtraCuentaDevuelveConflictoSinGuardar() {
        Usuario usuario = Usuario.builder().id(17L).rol("VENDEDOR").build();
        when(usuarioRepository.findById(17L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByCorreoIgnoreCase("ocupado@example.com"))
                .thenReturn(Optional.of(Usuario.builder().id(18L).build()));
        var request = new UsuarioUpdateRequest();
        request.setNombre("Usuario actualizado");
        request.setCorreo("OCUPADO@example.com");
        request.setRol("ENCARGADO");

        var error = assertThrows(ApplicationException.class,
                () -> usuarioService.actualizar(17L, request));

        assertEquals(ApplicationException.Type.CONFLICT, error.getType());
        assertEquals("VENDEDOR", usuario.getRol());
        verify(usuarioRepository, never()).saveAndFlush(any(Usuario.class));
    }

    @Test
    void actualizarUsuarioInexistenteDevuelveNoEncontrado() {
        when(usuarioRepository.findById(404L)).thenReturn(Optional.empty());

        var error = assertThrows(ApplicationException.class,
                () -> usuarioService.actualizar(404L, new UsuarioUpdateRequest()));

        assertEquals(ApplicationException.Type.NOT_FOUND, error.getType());
        verify(usuarioRepository, never()).saveAndFlush(any(Usuario.class));
    }

    @Test
    void desactivarPropiaCuentaDevuelveConflictoSinAccederAlRepositorio() {
        var error = assertThrows(ApplicationException.class,
                () -> usuarioService.desactivar(17L, "17"));

        assertEquals(ApplicationException.Type.CONFLICT, error.getType());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void desactivarOtraCuentaGuardaElEstadoSinEliminarla() {
        Usuario usuario = Usuario.builder().id(17L).activo(true).build();
        when(usuarioRepository.findById(17L)).thenReturn(Optional.of(usuario));

        usuarioService.desactivar(17L, "20");

        assertFalse(usuario.getActivo());
        assertFalse(usuario.isEliminado());
        verify(usuarioRepository).saveAndFlush(usuario);
        verifyNoInteractions(historialUsuarioRepository);
    }

    @Test
    void eliminarArchivaElPerfilAnonimizaLaCuentaYConservaSuReferencia() {
        LocalDateTime fechaCreacion = LocalDateTime.parse("2026-01-02T03:04:05");
        Usuario usuario = Usuario.builder()
                .id(17L)
                .nombre("Cliente")
                .correo("cliente@example.com")
                .passwordHash("hash-original")
                .rol("CLIENTE")
                .activo(true)
                .fechaCreacion(fechaCreacion)
                .build();
        when(usuarioRepository.findById(17L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode(any(String.class))).thenReturn("hash-aleatorio");

        usuarioService.eliminar(17L);

        ArgumentCaptor<HistorialUsuario> historial =
                ArgumentCaptor.forClass(HistorialUsuario.class);
        verify(historialUsuarioRepository).saveAndFlush(historial.capture());
        assertEquals(17L, historial.getValue().getUsuarioId());
        assertEquals("Cliente", historial.getValue().getNombre());
        assertEquals("cliente@example.com", historial.getValue().getCorreo());
        assertEquals("CLIENTE", historial.getValue().getRol());
        assertEquals(fechaCreacion, historial.getValue().getFechaCreacion());

        assertEquals("Cuenta eliminada 17", usuario.getNombre());
        assertEquals("eliminada+17@example.invalid", usuario.getCorreo());
        assertEquals("hash-aleatorio", usuario.getPasswordHash());
        assertFalse(usuario.getActivo());
        assertTrue(usuario.isEliminado());
        verify(usuarioRepository).saveAndFlush(usuario);
    }

    @Test
    void eliminarUsuarioInexistenteDevuelve404() {
        when(usuarioRepository.findById(404L)).thenReturn(Optional.empty());

        ApplicationException exception = assertThrows(
                ApplicationException.class,
                () -> usuarioService.eliminar(404L));

        assertEquals(ApplicationException.Type.NOT_FOUND, exception.getType());
    }

    @Test
    void consultarUsuarioEliminadoDevuelve404() {
        when(usuarioRepository.findById(17L))
                .thenReturn(Optional.of(Usuario.builder()
                        .id(17L)
                        .eliminado(true)
                        .build()));

        ApplicationException exception = assertThrows(
                ApplicationException.class,
                () -> usuarioService.obtenerPorId(17L));

        assertEquals(ApplicationException.Type.NOT_FOUND, exception.getType());
    }

    @Test
    void listadoOmiteCuentasEliminadas() {
        when(usuarioRepository.findAllByEliminadoFalse())
                .thenReturn(List.of(Usuario.builder()
                        .id(17L)
                        .nombre("Cliente")
                        .correo("cliente@example.com")
                        .rol("CLIENTE")
                        .activo(true)
                        .build()));

        List<UsuarioResponse> usuarios = usuarioService.listarUsuarios();

        assertEquals(1, usuarios.size());
        assertEquals(17L, usuarios.get(0).getId());
        verify(usuarioRepository).findAllByEliminadoFalse();
    }
}
