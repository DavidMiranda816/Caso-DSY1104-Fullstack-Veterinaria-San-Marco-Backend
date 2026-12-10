package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaRequest;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaUpdateRequest;
import cl.veterinariasanmarcos.veterinaria_backend.mapper.MascotaMapper;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.repository.EspecieMascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.MascotaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MascotaServiceTest {
    @Mock private MascotaRepository mascotas;
    @Mock private EspecieMascotaRepository especies;
    @Mock private UsuarioRepository usuarios;
    private MascotaService service;

    @BeforeEach
    void preparar() {
        service = new MascotaService(mascotas, especies, usuarios, new MascotaMapper());
        when(especies.findByCodigo(any())).thenAnswer(invocation ->
                "PERRO".equals(invocation.getArgument(0)) ? Optional.of(especie("PERRO")) : Optional.empty());
        when(mascotas.saveAndFlush(any())).thenAnswer(invocation -> {
            Mascota mascota = invocation.getArgument(0);
            if (mascota.getId() == null) mascota.setId(10L);
            if (mascota.getVersion() == null) mascota.setVersion(0L);
            return mascota;
        });
    }

    @Test
    void registraConCamposObligatoriosYOpcionalesNormalizados() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente(101L)));
        MascotaRequest request = request();
        request.setNumeroMicrochip("  ab 12-3 ");
        MascotaService service = this.service;

        var response = service.crear(request, actor("CLIENTE", 101L));

        assertEquals(101L, response.getPropietarioId());
        assertEquals("AB12-3", response.getNumeroMicrochip());
        assertEquals(SexoMascota.DESCONOCIDO, response.getSexo());
        verify(mascotas).saveAndFlush(any(Mascota.class));
    }

    @Test
    void validaFechaFuturaEspecieYMicrochipDuplicado() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente(101L)));
        MascotaRequest futura = request();
        futura.setFechaNacimiento(LocalDate.now().plusDays(1));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.crear(futura, actor("CLIENTE", 101L)));

        MascotaRequest especieInvalida = request();
        especieInvalida.setEspecie("DRAGON");
        assertStatus(HttpStatus.NOT_FOUND, () -> service.crear(especieInvalida, actor("CLIENTE", 101L)));

        MascotaRequest microchipDuplicado = request();
        microchipDuplicado.setNumeroMicrochip("AA1");
        when(mascotas.existsByNumeroMicrochip("AA1")).thenReturn(true);
        assertStatus(HttpStatus.CONFLICT, () -> service.crear(microchipDuplicado, actor("CLIENTE", 101L)));
    }

    @Test
    void clienteSoloListaSusMascotasYNoPuedeSuplantarPropietario() {
        when(mascotas.findAllByPropietarioIdAndActivoTrueOrderByNombreAscIdAsc(101L)).thenReturn(List.of(mascota(10L, 101L, true)));
        assertEquals(1, service.listar(actor("CLIENTE", 101L), true).size());
        verify(mascotas).findAllByPropietarioIdAndActivoTrueOrderByNombreAscIdAsc(101L);
        verify(mascotas, never()).findAllByActivoTrueOrderByNombreAscIdAsc();

        MascotaRequest request = request();
        request.setPropietarioId(202L);
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente(101L)));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.crear(request, actor("CLIENTE", 101L)));
    }

    @Test
    void recepcionistaPuedeRegistrarPeroNoDesactivar() {
        when(usuarios.findById(101L)).thenReturn(Optional.of(cliente(101L)));
        MascotaRequest request = request();
        request.setPropietarioId(101L);
        var response = service.crear(request, actor("RECEPCIONISTA", 900L));
        assertEquals(101L, response.getPropietarioId());
        assertStatus(HttpStatus.FORBIDDEN, () -> service.desactivar(10L, actor("RECEPCIONISTA", 900L)));
    }

    @Test
    void listadoDePersonalPuedeIncluirInactivasYDesactivacionEsLogica() {
        when(mascotas.findAllByOrderByNombreAscIdAsc()).thenReturn(List.of(mascota(10L, 101L, false)));
        assertEquals(1, service.listar(actor("ADMIN", 900L), false).size());
        Mascota mascota = mascota(10L, 101L, true);
        when(mascotas.findById(10L)).thenReturn(Optional.of(mascota));
        service.desactivar(10L, actor("ADMIN", 900L));
        assertTrue(!mascota.getActivo());
    }

    @Test
    void conflictoDeVersionSePropagaParaTraducirseA409() {
        Mascota mascota = mascota(10L, 101L, true);
        when(mascotas.findById(10L)).thenReturn(Optional.of(mascota));
        when(mascotas.saveAndFlush(mascota)).thenThrow(new ObjectOptimisticLockingFailureException(Mascota.class, 10L));
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> service.desactivar(10L, actor("ADMIN", 900L)));
    }

    @Test
    void actualizaConVersionCorrectaYNoPermiteVersionDesactualizada() {
        Mascota mascota = mascota(10L, 101L, true);
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(mascota));
        MascotaUpdateRequest request = updateRequest(0L);

        var response = service.actualizar(10L, request, actor("CLIENTE", 101L));

        assertEquals("Actualizada", response.getNombre());
        assertEquals(101L, response.getPropietarioId());
        mascota.setVersion(2L);
        assertStatus(HttpStatus.CONFLICT,
                () -> service.actualizar(10L, updateRequest(1L), actor("CLIENTE", 101L)));
    }

    @Test
    void noActualizaInactivaYDesactivacionRepetidaNoGuarda() {
        Mascota inactiva = mascota(10L, 101L, false);
        when(mascotas.findByIdAndPropietarioId(10L, 101L)).thenReturn(Optional.of(inactiva));
        assertStatus(HttpStatus.CONFLICT,
                () -> service.actualizar(10L, updateRequest(0L), actor("CLIENTE", 101L)));

        service.desactivar(10L, actor("CLIENTE", 101L));
        verify(mascotas, never()).saveAndFlush(any(Mascota.class));
    }

    @Test
    void adminYRecepcionistaSoloPuedenUsarClientesActivos() {
        MascotaRequest request = request();
        request.setPropietarioId(202L);
        when(usuarios.findById(202L)).thenReturn(Optional.of(cliente(202L)));
        var inactive = cliente(202L);
        inactive.setActivo(false);
        when(usuarios.findById(202L)).thenReturn(Optional.of(inactive));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.crear(request, actor("ADMIN", 900L)));

        var admin = usuario(202L, "ADMIN", true);
        when(usuarios.findById(202L)).thenReturn(Optional.of(admin));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.crear(request, actor("RECEPCIONISTA", 900L)));
    }

    private MascotaRequest request() {
        MascotaRequest request = new MascotaRequest();
        request.setNombre(" Firulais ");
        request.setEspecie(" perro ");
        request.setRaza("Mestizo");
        request.setPesoKg(new BigDecimal("4.20"));
        return request;
    }

    private MascotaUpdateRequest updateRequest(Long version) {
        MascotaUpdateRequest request = new MascotaUpdateRequest();
        request.setNombre("Actualizada");
        request.setEspecie("PERRO");
        request.setPesoKg(new BigDecimal("5.00"));
        request.setVersion(version);
        return request;
    }

    private Mascota mascota(Long id, Long propietarioId, boolean activo) {
        Mascota mascota = new Mascota();
        mascota.setId(id);
        mascota.setPropietario(cliente(propietarioId));
        mascota.setEspecie(especie("PERRO"));
        mascota.setNombre("Firulais");
        mascota.setSexo(SexoMascota.DESCONOCIDO);
        mascota.setActivo(activo);
        mascota.setVersion(0L);
        return mascota;
    }

    private EspecieMascota especie(String codigo) {
        return EspecieMascota.builder().id(1L).codigo(codigo).build();
    }

    private Usuario cliente(Long id) {
        return usuario(id, "CLIENTE", true);
    }

    private Usuario usuario(Long id, String rol, boolean activo) {
        return Usuario.builder().id(id).nombre("Cuenta " + id).correo("cuenta" + id + "@ejemplo.cl")
                .rol(rol).activo(activo).build();
    }

    private Authentication actor(String rol, Long id) {
        return new TestingAuthenticationToken(id.toString(), null, "ROLE_" + rol);
    }

    private void assertStatus(HttpStatus status, org.junit.jupiter.api.function.Executable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action).getStatusCode());
    }
}
