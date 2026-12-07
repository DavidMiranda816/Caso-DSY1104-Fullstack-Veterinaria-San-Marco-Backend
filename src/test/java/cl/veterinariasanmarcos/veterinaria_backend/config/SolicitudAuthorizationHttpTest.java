package cl.veterinariasanmarcos.veterinaria_backend.config;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import cl.veterinariasanmarcos.veterinaria_backend.controller.SolicitudController;
import cl.veterinariasanmarcos.veterinaria_backend.exception.ApiExceptionHandler;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.SolicitudMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.repository.SolicitudRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.ServicioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.services.SolicitudService;
import cl.veterinariasanmarcos.veterinaria_backend.services.AgendaBloqueoService;
import cl.veterinariasanmarcos.veterinaria_backend.services.DisponibilidadService;
import cl.veterinariasanmarcos.veterinaria_backend.services.ServicioCompatibilidadService;

// Solo MVC, servicio y repositorios simulados: no se carga JPA ni una conexión de BD.
@WebMvcTest(SolicitudController.class)
@Import({SecurityConfig.class, SolicitudService.class, SolicitudMapper.class, ApiExceptionHandler.class})
@TestPropertySource(properties = {
        "spring.config.location=optional:classpath:/solicitudes-http-test-isolated.properties",
        "spring.flyway.enabled=false",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.jwt.issuer=solicitudes-test",
        "app.cors.allowed-origins=http://localhost"
})
class SolicitudAuthorizationHttpTest {
    private static final String BASE = "/api/v1/solicitudes";
    private static final String CREAR = """
            {"mascotaId":1,"servicioId":2,"fechaHora":"2099-11-22T10:30:00","motivo":"Consulta general: Control anual"}
            """;
    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private SolicitudRepository solicitudes;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private MascotaRepository mascotas;
    @MockitoBean private ServicioRepository servicios;
    @MockitoBean private DisponibilidadService disponibilidad;
    @MockitoBean private ServicioCompatibilidadService compatibilidad;
    @MockitoBean private AgendaBloqueoService agendaBloqueo;
    private Solicitud solicitud;

    @BeforeEach
    void preparar() {
        solicitud = new Solicitud();
        solicitud.setId(15L);
        solicitud.setCliente(usuario("CLIENTE"));
        solicitud.setMascota("Firulais");
        solicitud.setMotivo("Consulta general: Control anual");
        solicitud.setEstado(EstadoSolicitud.PENDIENTE);
        solicitud.setFechaHora(LocalDateTime.of(2099, 11, 22, 10, 30));
        solicitud.setFechaCreacion(LocalDateTime.of(2026, 11, 26, 10, 0));
        when(solicitudes.findById(15L)).thenReturn(Optional.of(solicitud));
        when(solicitudes.findByIdForUpdate(15L)).thenReturn(Optional.of(solicitud));
        when(solicitudes.findByIdAndClienteId(15L, 101L)).thenReturn(Optional.of(solicitud));
        when(solicitudes.findByClienteIdOrderByFechaHoraAscIdAsc(101L)).thenReturn(List.of(solicitud));
        when(solicitudes.findAllByOrderByFechaHoraAscIdAsc()).thenReturn(List.of(solicitud));
        when(solicitudes.saveAndFlush(any())).thenAnswer(invocation -> {
            Solicitud guardada = invocation.getArgument(0);
            guardada.setId(15L);
            guardada.setFechaCreacion(solicitud.getFechaCreacion());
            return guardada;
        });
        Mascota mascota = new Mascota();
        mascota.setId(1L);
        mascota.setNombre("Firulais");
        mascota.setActivo(true);
        mascota.setEspecie(EspecieMascota.builder().id(1L).codigo("PERRO").build());
        when(mascotas.findByIdAndPropietarioIdForUpdate(1L, 101L)).thenReturn(Optional.of(mascota));
        Servicio servicio = Servicio.builder().id(2L).codigo("SV001").nombre("Consulta general")
                .duracionMinutos(30).precio(new java.math.BigDecimal("15000"))
                .activo(true).requiereCoordinacion(false).build();
        when(servicios.findByIdAndActivoTrueForUpdate(2L)).thenReturn(Optional.of(servicio));
        when(disponibilidad.validarInicioActual(any(), eq(30))).thenReturn(LocalDateTime.of(2099, 11, 22, 11, 0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENTE", "RECEPCIONISTA", "ADMIN", "VENDEDOR", "ENCARGADO"})
    void matrizCompletaDePermisos(String rol) throws Exception {
        String token = token(rol);
        boolean lectura = List.of("CLIENTE", "RECEPCIONISTA", "ADMIN").contains(rol);
        boolean cambio = List.of("RECEPCIONISTA", "ADMIN").contains(rol);
        mvc.perform(post(BASE).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(CREAR))
                .andExpect(status().is(rol.equals("CLIENTE") ? 201 : 403));
        mvc.perform(get(BASE).header("Authorization", token)).andExpect(status().is(lectura ? 200 : 403));
        mvc.perform(get(BASE + "/15").header("Authorization", token)).andExpect(status().is(lectura ? 200 : 403));
        mvc.perform(patch(BASE + "/15/estado").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CONFIRMADA\"}"))
                .andExpect(status().is(cambio ? 200 : 403));
        mvc.perform(delete(BASE + "/15").header("Authorization", token))
                .andExpect(status().is(rol.equals("ADMIN") ? 204 : 403));
    }

    @Test
    void todosLosEndpointsRequierenAutenticacion() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREAR)).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE + "/15")).andExpect(status().isUnauthorized());
        mvc.perform(patch(BASE + "/15/estado").contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"CONFIRMADA\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete(BASE + "/15")).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE).header("Authorization", "Bearer invalido")).andExpect(status().isUnauthorized());
        verify(solicitudes, never()).saveAndFlush(any());
    }

    @Test
    void usuarioDesactivadoNoPuedeAcceder() throws Exception {
        String token = token("CLIENTE");
        Usuario desactivado = usuario("CLIENTE");
        desactivado.setActivo(false);
        when(usuarios.findById(101L)).thenReturn(Optional.of(desactivado));
        mvc.perform(get(BASE).header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void crearRespetaJsonYNoPermiteSuplantarClienteNiEstado() throws Exception {
        String body = CREAR.trim().replace("}", ",\"clienteId\":999,\"estado\":\"COMPLETADA\",\"tipo\":\"PEDIDO\"}");
        mvc.perform(post(BASE).header("Authorization", token("CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mascotaId").value(1))
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.tipo").value("CITA"))
                .andExpect(jsonPath("$.clienteId").value(101))
                .andExpect(jsonPath("$.clienteNombre").value("Cuenta 101"))
                .andExpect(jsonPath("$.clienteCorreo").value("cuenta-101@ejemplo.cl"))
                .andExpect(jsonPath("$.mascota").value("Firulais"))
                .andExpect(jsonPath("$.motivo").value("Consulta general: Control anual"))
                .andExpect(jsonPath("$.fechaHora").value("2099-11-22T10:30:00"))
                .andExpect(jsonPath("$.fechaCreacion").value("2026-11-26T10:00:00"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.servicioId").value(2))
                .andExpect(jsonPath("$.servicio").value("Consulta general"))
                .andExpect(jsonPath("$.precioHistorico").value(15000.0))
                .andExpect(jsonPath("$.duracionReservadaMinutos").value(30))
                .andExpect(jsonPath("$.fechaHoraFin").value("2099-11-22T11:00:00"))
                .andExpect(jsonPath("$.origen").value("NUEVA"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.cliente").doesNotExist())
                .andExpect(jsonPath("$.version").doesNotExist());
    }

    static Stream<String> creacionesInvalidas() {
        return Stream.of("{}", "{\"mascota\":\"Firulais\",\"fechaHora\":\"2099-11-23T10:30:00\",\"motivo\":\"Control\"}",
                CREAR.replace("1", "0"), CREAR.replace("2", "0"),
                CREAR.replace("Consulta general: Control anual", " "),
                CREAR.replace("Consulta general: Control anual", "x".repeat(501)),
                CREAR.replace("2099-11-22T10:30", "2000-01-01T10:30"),
                CREAR.replace("2099-11-22T10:30", "fecha-invalida"));
    }

    @ParameterizedTest
    @MethodSource("creacionesInvalidas")
    void validacionesDeCreacionDevuelven400(String body) throws Exception {
        mvc.perform(post(BASE).header("Authorization", token("CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensaje", not(emptyOrNullString())));
        verify(solicitudes, never()).saveAndFlush(any());
    }

    @Test
    void propiedadEInexistenciaDevuelven404() throws Exception {
        when(solicitudes.findByIdAndClienteId(15L, 101L)).thenReturn(Optional.empty());
        mvc.perform(get(BASE + "/15").header("Authorization", token("CLIENTE")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.mensaje").value("Solicitud no encontrada"));
        String token = token("ADMIN");
        mvc.perform(get(BASE + "/999").header("Authorization", token)).andExpect(status().isNotFound());
        mvc.perform(patch(BASE + "/999/estado").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CONFIRMADA\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(BASE + "/999").header("Authorization", token)).andExpect(status().isNotFound());
    }

    @Test
    void clienteSoloRecibeListadoPropio() throws Exception {
        mvc.perform(get(BASE).header("Authorization", token("CLIENTE")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].clienteId").value(101));
        verify(solicitudes).findByClienteIdOrderByFechaHoraAscIdAsc(101L);
        verify(solicitudes, never()).findAllByOrderByFechaHoraAscIdAsc();
    }

    @Test
    void completarPendienteYRepetirEstadoDevuelven409ConMensaje() throws Exception {
        for (String estado : List.of("COMPLETADA", "PENDIENTE")) {
            mvc.perform(patch(BASE + "/15/estado").header("Authorization", token("RECEPCIONISTA"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"" + estado + "\"}"))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.mensaje", not(emptyOrNullString())));
        }
        verify(solicitudes, never()).saveAndFlush(any());
    }

    @Test
    void reprogramacionYValidacionDeFecha() throws Exception {
        String token = token("RECEPCIONISTA");
        for (String body : List.of("{}", "{\"estado\":\"OTRO\"}", "{\"estado\":\"REPROGRAMADA\"}",
                "{\"estado\":\"REPROGRAMADA\",\"fechaHora\":\"2000-01-01T10:30\"}",
                "{\"estado\":\"CONFIRMADA\",\"fechaHora\":\"2099-12-10T11:45\"}")) {
            mvc.perform(patch(BASE + "/15/estado").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensaje", not(emptyOrNullString())));
        }
        mvc.perform(patch(BASE + "/15/estado").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"REPROGRAMADA\",\"fechaHora\":\"2099-12-10T11:45\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("REPROGRAMADA"))
                .andExpect(jsonPath("$.fechaHora").value("2099-12-10T11:45:00"));
    }

    @Test
    void excepcionDeConcurrenciaEnCambioYEliminacionSeTraduceA409() throws Exception {
        doThrow(new ObjectOptimisticLockingFailureException(Solicitud.class, 15L)).when(solicitudes).saveAndFlush(any());
        String token = token("ADMIN");
        mvc.perform(patch(BASE + "/15/estado").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CONFIRMADA\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.mensaje", containsString("Actualiza")));
        doThrow(new ObjectOptimisticLockingFailureException(Solicitud.class, 15L)).when(solicitudes).saveAndFlush(any());
        mvc.perform(delete(BASE + "/15").header("Authorization", token))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.mensaje", containsString("Actualiza")));
    }

    private Usuario usuario(String rol) {
        return Usuario.builder().id(101L).nombre("Cuenta 101").correo("cuenta-101@ejemplo.cl")
                .rol(rol).activo(true).build();
    }

    private String token(String rol) {
        when(usuarios.findById(101L)).thenReturn(Optional.of(usuario(rol)));
        Instant now = Instant.now();
        // El rol del JWT difiere deliberadamente: manda el rol actual de la cuenta consultada por SecurityConfig.
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("solicitudes-test").subject("101")
                .issuedAt(now).expiresAt(now.plusSeconds(120)).claim("roles", List.of("ADMIN")).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
