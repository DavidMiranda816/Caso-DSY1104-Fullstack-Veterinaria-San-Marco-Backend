package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.Instant;
import java.time.LocalDate;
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
import cl.veterinariasanmarcos.veterinaria_backend.services.DisponibilidadService;
import cl.veterinariasanmarcos.veterinaria_backend.services.ServicioService;
import cl.veterinariasanmarcos.veterinaria_backend.services.AgendaBloqueoService;
import cl.veterinariasanmarcos.veterinaria_backend.dto.DisponibilidadResponse;

@WebMvcTest(controllers = ServicioController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {"app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "app.jwt.issuer=test-issuer", "app.jwt.duration-seconds=3600", "app.cors.allowed-origins=http://localhost"})
class ServicioAuthorizationHttpTest {
    @MockitoBean private AgendaBloqueoService agendaBloqueo;
    @Autowired MockMvc mockMvc;
    @Autowired JwtEncoder jwtEncoder;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean ServicioService servicios;
    @MockitoBean DisponibilidadService disponibilidadService;

    @Test void listadoActivoEsPublico() throws Exception { when(servicios.listar(true)).thenReturn(List.of()); mockMvc.perform(get("/api/v1/servicios")).andExpect(status().isOk()); }
    @Test void disponibilidadRequiereAutenticacion() throws Exception {
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "2026-12-07"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(disponibilidadService);
    }
    @Test void clientePuedeConsultarDisponibilidad() throws Exception {
        when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol("CLIENTE").activo(true).build()));
        when(disponibilidadService.consultar(1L, java.time.LocalDate.of(2026, 12, 7)))
                .thenReturn(DisponibilidadResponse.builder().servicioId(1L).fecha(java.time.LocalDate.of(2026, 12, 7)).horasInicio(List.of()).build());
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "2026-12-07")
                .header("Authorization", "Bearer " + token("8")))
                .andExpect(status().isOk());
        verify(disponibilidadService).consultar(1L, java.time.LocalDate.of(2026, 12, 7));
    }
    @Test void recepcionistaYAdminPuedenConsultarDisponibilidad() throws Exception {
        when(disponibilidadService.consultar(1L, LocalDate.of(2026, 12, 7)))
                .thenReturn(DisponibilidadResponse.builder().servicioId(1L).fecha(LocalDate.of(2026, 12, 7)).horasInicio(List.of()).build());
        for (String rol : List.of("RECEPCIONISTA", "ADMIN")) {
            when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol(rol).activo(true).build()));
            mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "2026-12-07")
                    .header("Authorization", "Bearer " + token("8")))
                    .andExpect(status().isOk());
        }
    }
    @Test void rolesNoAutorizadosReciben403() throws Exception {
        when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol("VENDEDOR").activo(true).build()));
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "2026-12-07")
                .header("Authorization", "Bearer " + token("8")))
                .andExpect(status().isForbidden());
    }
    @Test void fechaAusenteEInvalidaReciben400() throws Exception {
        when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol("CLIENTE").activo(true).build()));
        String auth = "Bearer " + token("8");
        when(disponibilidadService.consultar(1L, null))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "La fecha es obligatoria"));
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").header("Authorization", auth))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "07-12-2026").header("Authorization", auth))
                .andExpect(status().isBadRequest());
        when(disponibilidadService.consultar(1L, LocalDate.of(2026, 12, 4)))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "La fecha no puede ser pasada"));
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "2026-12-04").header("Authorization", auth))
                .andExpect(status().isBadRequest());
    }
    @Test void erroresDeDisponibilidadConservanCodigosHttp() throws Exception {
        when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol("CLIENTE").activo(true).build()));
        String auth = "Bearer " + token("8");
        when(disponibilidadService.consultar(1L, LocalDate.of(2026, 12, 7)))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Servicio no encontrado"));
        mockMvc.perform(get("/api/v1/servicios/1/disponibilidad").param("fecha", "2026-12-07").header("Authorization", auth))
                .andExpect(status().isNotFound());
        when(disponibilidadService.consultar(2L, LocalDate.of(2026, 12, 7)))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "El servicio requiere coordinación directa con recepción"));
        mockMvc.perform(get("/api/v1/servicios/2/disponibilidad").param("fecha", "2026-12-07").header("Authorization", auth))
                .andExpect(status().isConflict());
    }
    @Test void crearRequiereAutenticacion() throws Exception { mockMvc.perform(post("/api/v1/servicios").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized()); verifyNoInteractions(servicios); }
    @Test void clienteNoPuedeCrear() throws Exception {
        when(usuarios.findById(8L)).thenReturn(java.util.Optional.of(cl.veterinariasanmarcos.veterinaria_backend.model.Usuario.builder().id(8L).rol("CLIENTE").activo(true).build()));
        mockMvc.perform(post("/api/v1/servicios").header("Authorization", "Bearer " + token("8")).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        verifyNoInteractions(servicios);
    }
    private String token(String subject) { Instant now = Instant.now(); JwtClaimsSet c = JwtClaimsSet.builder().issuer("test-issuer").subject(subject).issuedAt(now).expiresAt(now.plusSeconds(60)).build(); return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), c)).getTokenValue(); }
}
