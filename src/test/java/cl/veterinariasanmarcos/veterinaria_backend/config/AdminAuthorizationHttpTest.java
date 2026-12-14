package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.controller.AuthController;
import cl.veterinariasanmarcos.veterinaria_backend.controller.UsuarioController;
import cl.veterinariasanmarcos.veterinaria_backend.dto.AdministradorRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioAltaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.UsuarioResponse;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.AuthService;
import cl.veterinariasanmarcos.veterinaria_backend.services.UsuarioService;

@WebMvcTest(controllers = {AuthController.class, UsuarioController.class})
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=test-issuer",
        "app.jwt.duration-seconds=3600",
        "app.cors.allowed-origins=http://localhost"
})
class AdminAuthorizationHttpTest {

    private static final String EDICION_SIN_ROL = """
            {"nombre":"Usuario actualizado","correo":"usuario@example.com"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private AuthService authService;

    @Test
    void activeAdminCanReadUserDetails() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(usuarioService.obtenerPorId(2L))
                .thenReturn(UsuarioResponse.builder()
                        .id(2L)
                        .nombre("Cliente")
                        .correo("cliente@example.com")
                        .rol("CLIENTE")
                        .activo(true)
                        .build());

        mockMvc.perform(get("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("7", "CLIENTE", 60)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("cliente@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void missingUserReturnsNotFound() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(usuarioService.obtenerPorId(404L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado"));

        mockMvc.perform(get("/api/v1/usuarios/404")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 60)))
                .andExpect(status().isNotFound());
    }

    @Test
    void activeAdminCanDeleteUser() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));

        mockMvc.perform(delete("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 60)))
                .andExpect(status().isNoContent());

        verify(usuarioService).eliminar(2L);
    }

    @Test
    void activeAdminCannotDeleteOwnAccount() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));

        mockMvc.perform(delete("/api/v1/usuarios/7")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 60)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("No puedes eliminar tu propia cuenta"));

        verifyNoInteractions(usuarioService);
    }

    @Test
    void nonAdminCannotDeleteUser() throws Exception {
        when(usuarioRepository.findById(8L))
                .thenReturn(Optional.of(usuario(8L, "RECEPCIONISTA", true)));

        mockMvc.perform(delete("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("8", "RECEPCIONISTA", 60)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(usuarioService);
    }

    @Test
    void activeAdminCanCreateAnotherAdmin() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(authService.registrarAdministrador(any(AdministradorRequest.class)))
                .thenReturn(UsuarioResponse.builder()
                        .id(12L)
                        .nombre("Nuevo admin")
                        .correo("nuevo@example.com")
                        .rol("ADMIN")
                        .activo(true)
                        .build());

        mockMvc.perform(post("/api/v1/auth/admin/registro")
                        .header("Authorization", "Bearer " + token("7", "CLIENTE", 60))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Nuevo admin",
                                  "correo": "nuevo@example.com",
                                  "password": "contrasena-segura"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @EnumSource(UsuarioAltaRequest.RolKaiju.class)
    void activeAdminCreatesKaijuUserWithRequestedRole(UsuarioAltaRequest.RolKaiju role)
            throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(authService.registrarUsuarioKaiju(any(UsuarioAltaRequest.class)))
                .thenReturn(UsuarioResponse.builder().id(12L).rol(role.name()).build());

        mockMvc.perform(post("/api/v1/usuarios")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaKaiju(role.name())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value(role.name()));

        verify(authService).registrarUsuarioKaiju(argThat(request -> request.getRol() == role));
    }

    @ParameterizedTest
    @ValueSource(strings = {"VENDEDOR", "ENCARGADO"})
    void kaijuProfilesCannotManageUsersEvenWithAnOldAdminClaim(String role) throws Exception {
        when(usuarioRepository.findById(8L))
                .thenReturn(Optional.of(usuario(8L, role, true)));
        String bearer = "Bearer " + token("8", "ADMIN", 3600);

        mockMvc.perform(post("/api/v1/usuarios")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaKaiju("VENDEDOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/admin/registro")
                        .header("Authorization", bearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/usuarios").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/usuarios/2")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EDICION_SIN_ROL))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/usuarios/2/desactivar").header("Authorization", bearer))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authService, usuarioService);
    }

    @Test
    void kaijuCreationRejectsVeterinaryRole() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));

        mockMvc.perform(post("/api/v1/usuarios")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 60))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(altaKaiju("CLIENTE")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    private String altaKaiju(String rol) {
        return """
                {
                  "nombre": "Usuario Kaiju",
                  "correo": "nuevo@example.com",
                  "password": "contrasena-segura",
                  "rol": "%s"
                }
                """.formatted(rol);
    }

    @Test
    void anyActiveRoleCanRevalidateItsSession() throws Exception {
        when(usuarioRepository.findById(11L))
                .thenReturn(Optional.of(usuario(11L, "CLIENTE", true)));
        when(authService.obtenerUsuarioActual("11"))
                .thenReturn(UsuarioResponse.builder()
                        .id(11L)
                        .nombre("Cliente")
                        .correo("cliente@example.com")
                        .rol("CLIENTE")
                        .activo(true)
                        .build());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token("11", "CLIENTE", 60)))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENTE", "RECEPCIONISTA"})
    void veterinaryProfilesCannotManageUsers(String role) throws Exception {
        when(usuarioRepository.findById(8L))
                .thenReturn(Optional.of(usuario(8L, role, true)));

        mockMvc.perform(get("/api/v1/usuarios")
                        .header("Authorization", "Bearer " + token("8", role, 3600)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(usuarioService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VENDEDOR", "ENCARGADO", "CLIENTE", "RECEPCIONISTA"})
    void adminCanAssignCanonicalRoleToUser(String role) throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(usuarioService.actualizar(eq(2L), any()))
                .thenReturn(UsuarioResponse.builder().id(2L).rol(role).build());

        mockMvc.perform(put("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("7", "VENDEDOR", 3600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(edicionConRol(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value(role));

        verify(usuarioService).actualizar(eq(2L), argThat(request -> role.equals(request.getRol())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMINISTRADOR", "ENCARGADO_INVENTARIO", "vendedor", ""})
    void adminCannotAssignInvalidRoleThroughUserUpdate(String role) throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));

        mockMvc.perform(put("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(edicionConRol(role)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(usuarioService);
    }

    @Test
    void adminCanEditWithoutSendingRole() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(usuarioService.actualizar(eq(2L), any()))
                .thenReturn(UsuarioResponse.builder().id(2L).rol("ENCARGADO").build());

        mockMvc.perform(put("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EDICION_SIN_ROL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ENCARGADO"));

        verify(usuarioService).actualizar(eq(2L), argThat(request -> request.getRol() == null));
    }

    @Test
    void userUpdateReturnsConflictForDuplicateEmail() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(usuarioService.actualizar(eq(2L), any()))
                .thenThrow(new ApplicationException(ApplicationException.Type.CONFLICT,
                        "El correo ya está registrado"));

        mockMvc.perform(put("/api/v1/usuarios/2")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EDICION_SIN_ROL))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("El correo ya está registrado"));
    }

    @Test
    void updatingMissingUserReturnsNotFound() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        when(usuarioService.actualizar(eq(404L), any()))
                .thenThrow(new ApplicationException(ApplicationException.Type.NOT_FOUND,
                        "Usuario no encontrado"));

        mockMvc.perform(put("/api/v1/usuarios/404")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EDICION_SIN_ROL))
                .andExpect(status().isNotFound());
    }

    @Test
    void activeAdminCanDeactivateAnotherAccount() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));

        mockMvc.perform(patch("/api/v1/usuarios/2/desactivar")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600)))
                .andExpect(status().isNoContent());

        verify(usuarioService).desactivar(2L, "7");
    }

    @Test
    void adminCannotDeactivateOwnAccount() throws Exception {
        when(usuarioRepository.findById(7L))
                .thenReturn(Optional.of(usuario(7L, "ADMIN", true)));
        doThrow(new ApplicationException(ApplicationException.Type.CONFLICT,
                "No puedes desactivar tu propia cuenta"))
                .when(usuarioService).desactivar(7L, "7");

        mockMvc.perform(patch("/api/v1/usuarios/7/desactivar")
                        .header("Authorization", "Bearer " + token("7", "ADMIN", 3600)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("No puedes desactivar tu propia cuenta"));
    }

    @Test
    void existingTokenReceivesUnauthorizedAfterAccountIsDisabled() throws Exception {
        when(usuarioRepository.findById(9L))
                .thenReturn(Optional.of(usuario(9L, "ADMIN", true)),
                        Optional.of(usuario(9L, "ADMIN", false)));
        when(usuarioService.listarUsuarios()).thenReturn(List.of());
        String bearer = "Bearer " + token("9", "ADMIN", 3600);

        mockMvc.perform(get("/api/v1/usuarios").header("Authorization", bearer))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/usuarios").header("Authorization", bearer))
                .andExpect(status().isUnauthorized());

        verify(usuarioService).listarUsuarios();
    }

    @Test
    void expiredTokenReceivesUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token("10", "ADMIN", -60)))
                .andExpect(status().isUnauthorized());
    }

    private String edicionConRol(String role) {
        return """
                {"nombre":"Usuario actualizado","correo":"usuario@example.com","rol":"%s"}
                """.formatted(role);
    }

    private Usuario usuario(Long id, String rol, boolean activo) {
        return Usuario.builder()
                .id(id)
                .rol(rol)
                .activo(activo)
                .build();
    }

    private String token(String subject, String role, long lifetimeSeconds) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("test-issuer")
                .subject(subject)
                .issuedAt(lifetimeSeconds < 0
                        ? now.plusSeconds(lifetimeSeconds - 1)
                        : now)
                .expiresAt(now.plusSeconds(lifetimeSeconds))
                .claim("roles", List.of(role))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims)).getTokenValue();
    }
}
