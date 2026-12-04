package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import cl.veterinariasanmarcos.veterinaria_backend.controller.ServicioController;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.ServicioService;

@WebMvcTest(controllers = ServicioController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {"app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "app.jwt.issuer=test-issuer", "app.jwt.duration-seconds=3600", "app.cors.allowed-origins=http://localhost"})
class ServicioAuthorizationHttpTest {
    @Autowired MockMvc mockMvc;
    @Autowired JwtEncoder jwtEncoder;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean ServicioService servicios;

    @Test void listadoActivoEsPublico() throws Exception { when(servicios.listar(true)).thenReturn(List.of()); mockMvc.perform(get("/api/v1/servicios")).andExpect(status().isOk()); }
    @Test void crearRequiereAutenticacion() throws Exception { mockMvc.perform(post("/api/v1/servicios").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized()); verifyNoInteractions(servicios); }
    @Test void clienteNoPuedeCrear() throws Exception {
        when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol("CLIENTE").activo(true).build()));
        mockMvc.perform(post("/api/v1/servicios").header("Authorization", "Bearer " + token("8")).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        verifyNoInteractions(servicios);
    }
    private String token(String subject) { Instant now = Instant.now(); JwtClaimsSet c = JwtClaimsSet.builder().issuer("test-issuer").subject(subject).issuedAt(now).expiresAt(now.plusSeconds(60)).build(); return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), c)).getTokenValue(); }
}
