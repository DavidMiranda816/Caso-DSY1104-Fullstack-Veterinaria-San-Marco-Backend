package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import cl.veterinariasanmarcos.veterinaria_backend.controller.MascotaController;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApiExceptionHandler;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.MascotaMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieMascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.MascotaService;
import cl.veterinariasanmarcos.veterinaria_backend.services.AgendaBloqueoService;

@WebMvcTest(MascotaController.class)
@Import({SecurityConfig.class, MascotaService.class, MascotaMapper.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "spring.config.location=optional:classpath:/mascotas-http-test-isolated.properties",
        "spring.flyway.enabled=false",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=mascotas-test",
        "app.cors.allowed-origins=http://localhost"
})
class MascotaAuthorizationHttpTest {
    @MockitoBean private AgendaBloqueoService agendaBloqueo;
    private static final String BASE = "/api/v1/mascotas";
    private static final String BODY = """
            {"nombre":"Firulais","especie":"PERRO","raza":"Mestizo","pesoKg":4.20}
            """;
    private static final String UPDATE_BODY = """
            {"nombre":"Firulais actualizado","especie":"PERRO","pesoKg":4.50,"version":0}
            """;

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private MascotaRepository mascotas;
    @MockitoBean private EspecieMascotaRepository especies;
    @MockitoBean private UsuarioRepository usuarios;

    @BeforeEach
    void preparar() {
        when(especies.findByCodigo("PERRO")).thenReturn(Optional.of(especie()));
        when(especies.findAllByOrderByCodigoAsc()).thenReturn(List.of(especie()));
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente(101L)));
        when(mascotas.saveAndFlush(any())).thenAnswer(invocation -> {
            Mascota mascota = invocation.getArgument(0);
            mascota.setId(10L);
            mascota.setVersion(0L);
            return mascota;
        });
    }

    @Test
    void catalogoSeExponeYClienteSoloVeSuListado() throws Exception {
        when(mascotas.findAllByPropietarioIdAndActivoTrueOrderByNombreAscIdAsc(101L))
                .thenReturn(List.of(mascota(10L, 101L, true)));

        mvc.perform(get(BASE + "/especies").header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("PERRO"));
        mvc.perform(get(BASE).header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].propietarioId").value(101));
    }

    @Test
    void clienteCreaConPropietarioDelJwtYNoPuedeSuplantarlo() throws Exception {
        mvc.perform(post(BASE).header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.propietarioId").value(101))
                .andExpect(jsonPath("$.nombre").value("Firulais"));

        mvc.perform(post(BASE).header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("}", ",\"propietarioId\":202}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminPuedeRegistrarYSoloAceptaClientesActivos() throws Exception {
        mvc.perform(post(BASE).header("Authorization", token("ADMIN", 900L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("}", ",\"propietarioId\":101}")))
                .andExpect(status().isCreated());

        when(usuarios.findById(202L)).thenReturn(Optional.of(usuario(202L, "CLIENTE", false)));
        mvc.perform(post(BASE).header("Authorization", token("ADMIN", 900L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("}", ",\"propietarioId\":202}")))
                .andExpect(status().isNotFound());

        when(usuarios.findById(303L)).thenReturn(Optional.of(usuario(303L, "ADMIN", true)));
        when(usuarios.findById(304L)).thenReturn(Optional.of(usuario(304L, "RECEPCIONISTA", true)));
        for (long propietarioId : List.of(303L, 304L)) {
            mvc.perform(post(BASE).header("Authorization", token("ADMIN", 900L))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(BODY.replace("}", ",\"propietarioId\":" + propietarioId + "}")))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void recepcionistaPuedeCrearParaClienteActivoPeroNoDesactivar() throws Exception {
        mvc.perform(post(BASE).header("Authorization", token("RECEPCIONISTA", 900L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("}", ",\"propietarioId\":101}")))
                .andExpect(status().isCreated());
        mvc.perform(patch(BASE + "/10/desactivar").header("Authorization", token("RECEPCIONISTA", 900L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void clienteAjenoRecibe404YValidacionesReciben400() throws Exception {
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.empty());
        when(mascotas.findByIdAndPropietarioIdForUpdate(10L, 101L)).thenReturn(Optional.empty());
        mvc.perform(put(BASE + "/10").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isNotFound());
        mvc.perform(get(BASE + "/10").header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isNotFound());
        mvc.perform(patch(BASE + "/10/desactivar").header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isNotFound());
        mvc.perform(post(BASE).header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\",\"especie\":\"PERRO\",\"pesoKg\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", not(emptyOrNullString())));
    }

    @Test
    void actualizacionValidaNoCambiaPropietarioYRechazaMascotaInactiva() throws Exception {
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        when(mascotas.findByIdAndPropietarioIdForUpdate(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        mvc.perform(put(BASE + "/10").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_BODY.replace("}", ",\"propietarioId\":202}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propietarioId").value(101));

        when(mascotas.findByIdAndPropietarioId(11L, 101L)).thenReturn(Optional.of(mascota(11L, 101L, false)));
        when(mascotas.findByIdAndPropietarioIdForUpdate(11L, 101L)).thenReturn(Optional.of(mascota(11L, 101L, false)));
        mvc.perform(put(BASE + "/11").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void versionDebeSerCorrectaNoPuedeFaltarNiSerNegativa() throws Exception {
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        when(mascotas.findByIdAndPropietarioIdForUpdate(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        mvc.perform(put(BASE + "/10").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_BODY.replace(",\"version\":0", ",\"version\":-1")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(BASE + "/10").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());

        Mascota desactualizada = mascota(10L, 101L, true);
        desactualizada.setVersion(1L);
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(desactualizada));
        when(mascotas.findByIdAndPropietarioIdForUpdate(10L, 101L)).thenReturn(Optional.of(desactualizada));
        mvc.perform(put(BASE + "/10").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void microchipVacioEsNullPesoCeroEsInvalidoYDesactivacionRepetidaEsIdempotente() throws Exception {
        mvc.perform(post(BASE).header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("}", ",\"numeroMicrochip\":\"   \"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroMicrochip").value(nullValue()));
        mvc.perform(post(BASE).header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("4.20", "0")))
                .andExpect(status().isBadRequest());

        clearInvocations(mascotas);
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, false)));
        when(mascotas.findByIdAndPropietarioIdForUpdate(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, false)));
        mvc.perform(patch(BASE + "/10/desactivar").header("Authorization", token("CLIENTE", 101L)))
                .andExpect(status().isNoContent());
        verify(mascotas, never()).saveAndFlush(any(Mascota.class));
    }

    @Test
    void vendedorYEncargadoNoTienenAcceso() throws Exception {
        for (String rol : List.of("VENDEDOR", "ENCARGADO")) {
            mvc.perform(get(BASE).header("Authorization", token(rol, 900L)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void conflictoDeVersionSeDevuelveComo409() throws Exception {
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        when(mascotas.findByIdAndPropietarioIdForUpdate(10L, 101L)).thenReturn(Optional.of(mascota(10L, 101L, true)));
        doThrow(new org.springframework.orm.ObjectOptimisticLockingFailureException(Mascota.class, 10L))
                .when(mascotas).saveAndFlush(any(Mascota.class));

        mvc.perform(put(BASE + "/10").header("Authorization", token("CLIENTE", 101L))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje", not(emptyOrNullString())));
    }

    private EspecieMascota especie() {
        return EspecieMascota.builder().id(1L).codigo("PERRO").build();
    }

    private Mascota mascota(Long id, Long propietarioId, boolean activo) {
        Mascota mascota = new Mascota();
        mascota.setId(id);
        mascota.setPropietario(cliente(propietarioId));
        mascota.setEspecie(especie());
        mascota.setNombre("Firulais");
        mascota.setActivo(activo);
        mascota.setVersion(0L);
        return mascota;
    }

    private Usuario cliente(Long id) {
        return usuario(id, "CLIENTE", true);
    }

    private Usuario usuario(Long id, String rol, boolean activo) {
        return Usuario.builder().id(id).nombre("Cuenta " + id).correo("cuenta" + id + "@ejemplo.cl")
                .rol(rol).activo(activo).build();
    }

    private String token(String rol, Long id) {
        when(usuarios.findById(id)).thenReturn(Optional.of(
                "CLIENTE".equals(rol) ? cliente(id) : Usuario.builder().id(id).nombre("Staff")
                        .correo("staff" + id + "@ejemplo.cl").rol(rol).activo(true).build()));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("mascotas-test").subject(id.toString())
                .issuedAt(now).expiresAt(now.plusSeconds(120)).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
