package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

import cl.veterinariasanmarcos.veterinaria_backend.dto.EstadoAvisoVacunacion;
import cl.veterinariasanmarcos.veterinaria_backend.model.AtencionClinica;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Usuario;
import cl.veterinariasanmarcos.veterinaria_backend.model.VacunaAdministrada;
import cl.veterinariasanmarcos.veterinaria_backend.repository.UsuarioRepository;
import cl.veterinariasanmarcos.veterinaria_backend.repository.VacunaAdministradaRepository;

@ExtendWith(MockitoExtension.class)
class AvisoVacunacionServiceTest {
    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-09T03:00:00Z"),
            ZoneId.of("UTC"));

    @Mock private VacunaAdministradaRepository vacunas;
    @Mock private UsuarioRepository usuarios;
    private AvisoVacunacionService service;

    @BeforeEach
    void preparar() {
        service = new AvisoVacunacionService(vacunas, usuarios, CLOCK);
    }

    @Test
    void clasificaLimitesYUsaProximaDosisNoVencimientoProducto() {
        stubActor(101L, "CLIENTE");
        var filas = List.of(
                vacuna(1L, 10L, 101L, "A", "A", HOY.minusDays(60), HOY.minusDays(1)),
                vacuna(2L, 10L, 101L, "B", "B", HOY.minusDays(60), HOY),
                vacuna(3L, 10L, 101L, "C", "C", HOY.minusDays(60), HOY.plusDays(1)),
                vacuna(4L, 10L, 101L, "D", "D", HOY.minusDays(60), HOY.plusDays(30)),
                vacuna(5L, 10L, 101L, "E", "E", HOY.minusDays(60), HOY.plusDays(31)));
        filas.get(4).setVencimientoProducto(HOY.minusYears(1));
        when(vacunas.findCandidatasAviso(101L)).thenReturn(filas);

        var avisos = service.listar(actor(101L, "CLIENTE"));
        assertEquals(List.of(EstadoAvisoVacunacion.VENCIDA, EstadoAvisoVacunacion.VENCE_HOY,
                EstadoAvisoVacunacion.PROXIMA, EstadoAvisoVacunacion.PROXIMA,
                EstadoAvisoVacunacion.PROGRAMADA), avisos.stream().map(a -> a.estado()).toList());
        assertEquals(List.of(-1L, 0L, 1L, 30L, 31L),
                avisos.stream().map(a -> a.diasRestantes()).toList());
    }

    @Test
    void omiteAusentesAnuladasInactivasYPropietariosArchivados() {
        stubActor(900L, "ADMIN");
        var ausente = vacuna(1L, 10L, 101L, "A", "A", HOY.minusDays(10), null);
        var anulada = vacuna(2L, 10L, 101L, "B", "B", HOY.minusDays(10), HOY);
        anulada.setVigente(false);
        var fechaAnulacion = vacuna(3L, 10L, 101L, "C", "C", HOY.minusDays(10), HOY);
        fechaAnulacion.setFechaAnulacion(LocalDateTime.now());
        var mascotaInactiva = vacuna(4L, 11L, 101L, "D", "D", HOY.minusDays(10), HOY);
        mascotaInactiva.getAtencion().getMascota().setActivo(false);
        var propietarioArchivado = vacuna(5L, 12L, 102L, "E", "E", HOY.minusDays(10), HOY);
        propietarioArchivado.getAtencion().getMascota().getPropietario().setEliminado(true);
        var propietarioInactivo = vacuna(6L, 13L, 103L, "F", "F", HOY.minusDays(10), HOY);
        propietarioInactivo.getAtencion().getMascota().getPropietario().setActivo(false);
        when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(ausente, anulada, fechaAnulacion,
                mascotaInactiva, propietarioArchivado, propietarioInactivo));
        assertEquals(List.of(), service.listar(actor(900L, "ADMIN")));
    }

    @Test
    void dosisPosteriorMismoCodigoSuprimeAnteriorInclusoSinNuevaProximaDosis() {
        stubActor(900L, "ADMIN");
        var anterior = vacuna(1L, 10L, 101L, "Rabia", "RAB", HOY.minusDays(60), HOY.minusDays(1));
        var posterior = vacuna(2L, 10L, 101L, "Antirrábica", "RAB", HOY.minusDays(2), null);
        var distinta = vacuna(3L, 10L, 101L, "Otra", "OTRA", HOY.minusDays(1), HOY.plusDays(1));
        when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(anterior, posterior, distinta));
        assertEquals(List.of(3L), service.listar(actor(900L, "ADMIN")).stream()
                .map(a -> a.vacunaId()).toList());
    }

    @Test
    void dosisPosteriorAnuladaNoSuprimeAvisoAnterior() {
        stubActor(900L, "ADMIN");
        var anterior = vacuna(1L, 10L, 101L, "Rabia", "RAB", HOY.minusDays(60), HOY);
        var posterior = vacuna(2L, 10L, 101L, "Rabia", "RAB", HOY.minusDays(1), null);
        posterior.setVigente(false);
        when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(anterior, posterior));
        assertEquals(List.of(1L), service.listar(actor(900L, "ADMIN")).stream()
                .map(a -> a.vacunaId()).toList());
    }

    @Test
    void dosisDeOtraMascotaOCodigoDistintoNoSuprime() {
        stubActor(900L, "ADMIN");
        var anterior = vacuna(1L, 10L, 101L, "Rabia", "RAB", HOY.minusDays(60), HOY);
        var otraMascota = vacuna(2L, 11L, 101L, "Rabia", "RAB", HOY.minusDays(1), null);
        var otroCodigo = vacuna(3L, 10L, 101L, "Rabia", "RAB-2", HOY.minusDays(1), null);
        when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(anterior, otraMascota, otroCodigo));
        assertEquals(List.of(1L), service.listar(actor(900L, "ADMIN")).stream()
                .map(a -> a.vacunaId()).toList());
    }

    @Test
    void idMayorConMismaFechaNoPruebaDosisClinicamentePosterior() {
        stubActor(900L, "ADMIN");
        var primera = vacuna(1L, 10L, 101L, "Rabia", "RAB", HOY.minusDays(10), HOY);
        var segunda = vacuna(2L, 10L, 101L, "Rabia", "RAB", HOY.minusDays(10), HOY.plusDays(1));
        when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(segunda, primera));
        assertEquals(List.of(1L, 2L), service.listar(actor(900L, "ADMIN")).stream()
                .map(a -> a.vacunaId()).toList());
    }

    @Test
    void noAgrupaNombresParecidosSinCodigoYCorreccionSoloMuestraReemplazo() {
        stubActor(900L, "ADMIN");
        var sinCodigo = vacuna(1L, 10L, 101L, "Rabia", null, HOY.minusDays(60), HOY);
        var parecido = vacuna(2L, 10L, 101L, "Rabia anual", null, HOY.minusDays(1), HOY.plusDays(30));
        var corregida = vacuna(3L, 10L, 101L, "Triple", "TRI", HOY.minusDays(10), HOY);
        corregida.setVigente(false);
        var reemplazo = vacuna(4L, 10L, 101L, "Triple", "TRI", HOY.minusDays(10), HOY.plusDays(1));
        reemplazo.setReferenciaOriginal(corregida);
        when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(sinCodigo, parecido, corregida, reemplazo));
        assertEquals(List.of(1L, 4L, 2L), service.listar(actor(900L, "ADMIN")).stream()
                .map(a -> a.vacunaId()).toList());
    }

    @Test
    void clienteSoloSusMascotasYOrdenDeterminista() {
        stubActor(101L, "CLIENTE");
        var ajena = vacuna(1L, 10L, 102L, "A", "A", HOY.minusDays(1), HOY);
        var segunda = vacuna(3L, 12L, 101L, "B", "B", HOY.minusDays(1), HOY);
        var primera = vacuna(2L, 11L, 101L, "C", "C", HOY.minusDays(1), HOY);
        when(vacunas.findCandidatasAviso(101L)).thenReturn(List.of(ajena, segunda, primera));
        assertEquals(List.of(2L, 3L), service.listar(actor(101L, "CLIENTE")).stream()
                .map(a -> a.vacunaId()).toList());
        verify(vacunas).findCandidatasAviso(101L);
    }

    @Test
    void personalAutorizadoConsultaTodosYCuentaArchivadaNoConsulta() {
        for (String rol : List.of("ADMIN", "RECEPCIONISTA")) {
            long id = rol.equals("ADMIN") ? 900L : 901L;
            stubActor(id, rol);
            when(vacunas.findCandidatasAviso(null)).thenReturn(List.of(
                    vacuna(1L, 10L, 101L, "A", "A", HOY.minusDays(1), HOY)));
            assertEquals(1, service.listar(actor(id, rol)).size());
        }
        var archivado = usuario(902L, "ADMIN");
        archivado.setEliminado(true);
        when(usuarios.findById(902L)).thenReturn(Optional.of(archivado));
        assertThrows(RuntimeException.class, () -> service.listar(actor(902L, "ADMIN")));
    }

    private void stubActor(Long id, String rol) {
        when(usuarios.findById(id)).thenReturn(Optional.of(usuario(id, rol)));
    }

    private static Authentication actor(Long id, String rol) {
        return new TestingAuthenticationToken(id.toString(), "", "ROLE_" + rol);
    }

    private static Usuario usuario(Long id, String rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setRol(rol);
        u.setActivo(true);
        return u;
    }

    private static VacunaAdministrada vacuna(Long id, Long mascotaId, Long propietarioId,
            String nombre, String codigo, LocalDate fecha, LocalDate proxima) {
        Usuario propietario = usuario(propietarioId, "CLIENTE");
        Mascota mascota = new Mascota();
        mascota.setId(mascotaId);
        mascota.setNombre("Mascota " + mascotaId);
        mascota.setActivo(true);
        mascota.setPropietario(propietario);
        AtencionClinica atencion = new AtencionClinica();
        atencion.setMascota(mascota);
        VacunaAdministrada vacuna = new VacunaAdministrada();
        vacuna.setId(id);
        vacuna.setAtencion(atencion);
        vacuna.setNombreHistorico(nombre);
        vacuna.setCodigoHistorico(codigo);
        vacuna.setFechaAdministracion(fecha);
        vacuna.setProximaDosis(proxima);
        return vacuna;
    }
}
