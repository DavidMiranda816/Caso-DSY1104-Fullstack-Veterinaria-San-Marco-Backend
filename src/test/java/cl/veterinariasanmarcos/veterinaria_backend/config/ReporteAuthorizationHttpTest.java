package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;

import cl.veterinariasanmarcos.veterinaria_backend.controller.ReporteController;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.ReporteService;

@WebMvcTest(controllers = ReporteController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=test-issuer",
        "app.jwt.duration-seconds=3600",
        "app.cors.allowed-origins=http://localhost"
})
class ReporteAuthorizationHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private ReporteService reporteService;

    @Test
    void reporteRequiereAutenticacion() throws Exception {
        mockMvc.perform(get("/api/v1/reportes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void clienteNoPuedeConsultarReporteAdministrativo() throws Exception {
        when(usuarioRepository.findById(8L))
                .thenReturn(Optional.of(Usuario.builder()
                        .id(8L)
                        .rol("CLIENTE")
                        .activo(true)
                        .build()));

        mockMvc.perform(get("/api/v1/reportes")
                        .header("Authorization", "Bearer " + token("8", "CLIENTE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reporteService);
    }

    @Test
    void administradorPuedeConsultarReporteConPeriodo() throws Exception {
        when(usuarioRepository.findById(9L))
                .thenReturn(Optional.of(Usuario.builder()
                        .id(9L)
                        .rol("ADMIN")
                        .activo(true)
                        .build()));

        mockMvc.perform(get("/api/v1/reportes")
                        .param("desde", "2026-12-01")
                        .param("hasta", "2026-12-07")
                        .header("Authorization", "Bearer " + token("9", "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void fechaConFormatoInvalidoDevuelve400() throws Exception {
        when(usuarioRepository.findById(9L))
                .thenReturn(Optional.of(Usuario.builder()
                        .id(9L)
                        .rol("ADMIN")
                        .activo(true)
                        .build()));

        mockMvc.perform(get("/api/v1/reportes")
                        .param("desde", "01-12-2026")
                        .header("Authorization", "Bearer " + token("9", "ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void periodoInvertidoDevuelve400SinGenerarReporte() throws Exception {
        when(usuarioRepository.findById(9L))
                .thenReturn(Optional.of(Usuario.builder()
                        .id(9L)
                        .rol("ADMIN")
                        .activo(true)
                        .build()));

        mockMvc.perform(get("/api/v1/reportes")
                        .param("desde", "2026-12-08")
                        .param("hasta", "2026-12-07")
                        .header("Authorization", "Bearer " + token("9", "ADMIN")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteService);
    }

    private String token(String subject, String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("test-issuer")
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("roles", List.of(role))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims)).getTokenValue();
    }
}
