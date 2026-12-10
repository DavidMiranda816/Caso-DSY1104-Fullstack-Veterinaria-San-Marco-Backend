package cl.veterinariasanmarcos.veterinaria_backend.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieServicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;

class ServicioCompatibilidadServiceTest {
    private final ServicioCompatibilidadService service = new ServicioCompatibilidadService();

    @Test
    void etiquetasGeneralesRespetanEspecies() {
        assertDoesNotThrow(() -> validar("PERRO", SexoMascota.MACHO, "Perro / Gato"));
        assertDoesNotThrow(() -> validar("GATO", SexoMascota.HEMBRA, "Perro / Gato"));
        assertDoesNotThrow(() -> validar("AVE", SexoMascota.DESCONOCIDO, "Ave / Conejo"));
        assertDoesNotThrow(() -> validar("CONEJO", SexoMascota.DESCONOCIDO, "Todas"));
    }

    @Test
    void etiquetasFemeninasYCodigosQuirurgicosRestringenSexo() {
        assertDoesNotThrow(() -> validar("PERRO", SexoMascota.HEMBRA, "Perra"));
        assertThrows(ResponseStatusException.class, () -> validar("PERRO", SexoMascota.MACHO, "Perra"));
        assertDoesNotThrow(() -> validarCodigo("PERRO", SexoMascota.MACHO, "CI002"));
        assertDoesNotThrow(() -> validarCodigo("GATO", SexoMascota.HEMBRA, "CI003"));
        assertThrows(ResponseStatusException.class, () -> validarCodigo("GATO", SexoMascota.DESCONOCIDO, "CI004"));
    }

    @Test
    void sexoDesconocidoSePermiteSinRestriccionYSeRechazaConRestriccion() {
        assertDoesNotThrow(() -> validar("PERRO", SexoMascota.DESCONOCIDO, "Perro"));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> validarCodigo("PERRO", SexoMascota.DESCONOCIDO, "CI001"));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void etiquetaDesconocidaNoSeConsideraUniversal() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> validar("PERRO", SexoMascota.MACHO, "Canino"));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    private void validar(String especie, SexoMascota sexo, String etiqueta) {
        service.validar(mascota(especie, sexo), servicio("SV001", etiqueta));
    }

    private void validarCodigo(String especie, SexoMascota sexo, String codigo) {
        service.validar(mascota(especie, sexo), servicio(codigo, codigo.equals("CI002") ? "Perro" :
                codigo.equals("CI004") ? "Gato" : codigo.equals("CI003") ? "Gata" : "Perra"));
    }

    private Mascota mascota(String especie, SexoMascota sexo) {
        Mascota mascota = new Mascota();
        mascota.setEspecie(EspecieMascota.builder().codigo(especie).build());
        mascota.setSexo(sexo);
        return mascota;
    }

    private Servicio servicio(String codigo, String... etiquetas) {
        Servicio servicio = Servicio.builder().codigo(codigo)
                .especies(new LinkedHashSet<>(Arrays.stream(etiquetas)
                        .map(nombre -> EspecieServicio.builder().nombre(nombre).build()).toList()))
                .build();
        return servicio;
    }
}
