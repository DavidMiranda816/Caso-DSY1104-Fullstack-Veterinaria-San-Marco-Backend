package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import cl.veterinariasanmarcos.veterinaria_backend.controller.AvisoVacunacionController;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApiExceptionHandler;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.AvisoVacunacionService;

@WebMvcTest(useDefaultFilters = false)
@Import({AvisoVacunacionController.class, SecurityConfig.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "spring.config.location=optional:classpath:/clinica-http-test-isolated.properties",
        "spring.flyway.enabled=false",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=clinica-test",
        "app.cors.allowed-origins=http://localhost"
})
class AvisoVacunacionAuthorizationHttpTest {
    private static final String URL = "/api/v1/vacunas/avisos";

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private AvisoVacunacionService service;

    @BeforeEach
    void preparar() {
        when(usuarios.findById(any())).thenAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            String rol = id.equals(900L) ? "ADMIN" : id.equals(901L) ? "RECEPCIONISTA" : "CLIENTE";
            Usuario usuario = new Usuario();
            usuario.setId(id);
            usuario.setRol(rol);
            usuario.setActivo(true);
            return Optional.of(usuario);
        });
    }

    @Test
    void clienteAdminYRecepcionistaPuedenLeer() throws Exception {
        when(service.listar(any(Authentication.class))).thenReturn(List.of());
        for (long id : List.of(101L, 900L, 901L)) {
            mvc.perform(get(URL).header("Authorization", token(id)))
                    .andExpect(status().isOk());
        }
        verify(service, org.mockito.Mockito.times(3)).listar(any(Authentication.class));
    }

    @Test
    void sinAutenticacionRetorna401() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void noAceptaPropietarioIdEnRuta() throws Exception {
        mvc.perform(get(URL + "/101").header("Authorization", token(101L)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    private String token(long id) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("clinica-test")
                .subject(Long.toString(id))
                .issuedAt(ahora.minusSeconds(60))
                .expiresAt(ahora.plusSeconds(3600))
                .build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
