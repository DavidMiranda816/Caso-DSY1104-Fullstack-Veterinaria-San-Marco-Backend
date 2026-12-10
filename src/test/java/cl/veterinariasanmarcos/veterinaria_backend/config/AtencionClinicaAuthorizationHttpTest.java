package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import cl.veterinariasanmarcos.veterinaria_backend.controller.AtencionClinicaController;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApplicationException;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApiExceptionHandler;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.AtencionClinicaService;

@WebMvcTest(useDefaultFilters = false)
@Import({AtencionClinicaController.class, SecurityConfig.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "spring.config.location=optional:classpath:/clinica-http-test-isolated.properties",
        "spring.flyway.enabled=false",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=clinica-test",
        "app.cors.allowed-origins=http://localhost"
})
class AtencionClinicaAuthorizationHttpTest {
    private static final String HISTORIAL = "/api/v1/mascotas/10/historial";
    private static final String VACUNAS = "/api/v1/mascotas/10/vacunas";
    private static final String ATENCION = "/api/v1/atenciones/40";
    private static final String NUEVA = "/api/v1/mascotas/10/atenciones";
    private static final String UPDATE = "/api/v1/atenciones/40";
    private static final String MEDICAMENTOS = "/api/v1/atenciones/40/medicamentos";
    private static final String VACUNAS_ATENCION = "/api/v1/atenciones/40/vacunas";
    private static final String ANULAR = "/api/v1/atenciones/40/medicamentos/60/anular";
    private static final String ANULAR_VACUNA = "/api/v1/atenciones/40/vacunas/70/anular";
    private static final String CORREGIR = "/api/v1/atenciones/40/medicamentos/60/correcciones";
    private static final String CORREGIR_VACUNA = "/api/v1/atenciones/40/vacunas/70/correcciones";

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private AtencionClinicaService service;

    @BeforeEach
    void preparar() {
        when(usuarios.findById(any())).thenAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            String rol = id.equals(900L) ? "ADMIN" : id.equals(901L) ? "RECEPCIONISTA" : "CLIENTE";
            return Optional.of(usuario(id, rol));
        });
    }

    @Test
    void clientePuedeConsultarRutasDeLectura() throws Exception {
        mvc.perform(get(HISTORIAL).header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isOk());
        mvc.perform(get(VACUNAS).header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isOk());
        mvc.perform(get(ATENCION).header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "RECEPCIONISTA"})
    void personalPuedeAccederAOperacionesDeEscritura(String rol) throws Exception {
        String personal = token(rol, rol.equals("ADMIN") ? 900L : 901L);
        String body = "{}";
        mvc.perform(post(NUEVA).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(put(UPDATE).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(MEDICAMENTOS).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(VACUNAS_ATENCION).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(ANULAR).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(ANULAR_VACUNA).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(CORREGIR).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(CORREGIR_VACUNA).header("Authorization", personal)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void clienteNoPuedeEscribirNiEliminar() throws Exception {
        String cliente = token("CLIENTE", 101L);
        mvc.perform(post(NUEVA).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(post(MEDICAMENTOS).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(post(VACUNAS_ATENCION).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(patch(ANULAR).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(patch(ANULAR_VACUNA).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(post(CORREGIR).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(post(CORREGIR_VACUNA).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        mvc.perform(put(UPDATE).with(csrf()).header("Authorization", cliente)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete(ATENCION).with(csrf()).header("Authorization", cliente))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void noAutenticadoRecibe401() throws Exception {
        mvc.perform(get(HISTORIAL)).andExpect(status().isUnauthorized());
        mvc.perform(post(NUEVA)).andExpect(status().isUnauthorized());
    }

    @Test
    void validacionDeDtoResponde400() throws Exception {
        mvc.perform(post(NUEVA).header("Authorization", token("ADMIN", 900L))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void conservaPropagacionDe404Y409() throws Exception {
        when(service.obtener(eq(40L), any(Authentication.class)))
                .thenThrow(new ApplicationException(ApplicationException.Type.NOT_FOUND, "Atención no encontrada"))
                .thenThrow(new ApplicationException(ApplicationException.Type.CONFLICT, "Conflicto de versión"));
        mvc.perform(get(ATENCION).header("Authorization", token("ADMIN", 900L)))
                .andExpect(status().isNotFound());
        mvc.perform(get(ATENCION).header("Authorization", token("ADMIN", 900L)))
                .andExpect(status().isConflict());
        when(service.obtener(eq(40L), any(Authentication.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Bloqueo transitorio"));
        mvc.perform(get(ATENCION).header("Authorization", token("ADMIN", 900L)))
                .andExpect(status().isServiceUnavailable());
    }

    private Usuario usuario(Long id, String rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        usuario.setActivo(true);
        return usuario;
    }

    private String token(String rol, Long id) {
        return token(rol, id, Instant.now().minusSeconds(60));
    }

    @Test
    void jwtVencidoSigueRechazado() throws Exception {
        mvc.perform(get(HISTORIAL).header("Authorization",
                token("CLIENTE", 101L, Instant.now().minusSeconds(7200))))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    private String token(String rol, Long id, Instant issuedAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("clinica-test")
                .subject(id.toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(3600))
                .claim("role", rol)
                .build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
