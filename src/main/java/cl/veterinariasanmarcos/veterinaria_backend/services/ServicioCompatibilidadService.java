package cl.veterinariasanmarcos.veterinaria_backend.services;

import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieServicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import cl.veterinariasanmarcos.veterinaria_backend.model.SexoMascota;

@Service
public class ServicioCompatibilidadService {
    private static final Set<String> ESPECIES = Set.of("PERRO", "GATO", "AVE", "CONEJO");

    public void validar(Mascota mascota, Servicio servicio) {
        String especieMascota = mascota.getEspecie().getCodigo().trim().toUpperCase(Locale.ROOT);
        boolean compatible = false;
        boolean sexoRestringido = false;
        boolean sexoCompatible = false;
        boolean sexoSinRestriccion = false;

        for (EspecieServicio especie : servicio.getEspecies()) {
            String etiqueta = especie.getNombre().trim();
            Set<String> especiesPermitidas = especiesDe(etiqueta);
            if (especiesPermitidas.isEmpty()) {
                throw conflicto("El servicio contiene una restricción de especie no reconocida");
            }
            if (especiesPermitidas.contains(especieMascota)) {
                compatible = true;
                if (etiqueta.equals("Perra") || etiqueta.equals("Gata") || etiqueta.equals("Perra / Gata")) {
                    sexoRestringido = true;
                    sexoCompatible |= mascota.getSexo() == SexoMascota.HEMBRA;
                } else {
                    sexoSinRestriccion = true;
                    sexoCompatible = true;
                }
            }
        }

        aplicarRestriccionPorCodigo(servicio, especieMascota, mascota.getSexo());
        if (!compatible) {
            throw conflicto("La especie de la mascota no es compatible con el servicio");
        }
        if (sexoRestringido && !sexoSinRestriccion && mascota.getSexo() == SexoMascota.DESCONOCIDO) {
            throw conflicto("El sexo de la mascota es necesario para este servicio");
        }
        if (sexoRestringido && !sexoCompatible) {
            throw conflicto("El sexo de la mascota no es compatible con el servicio");
        }
    }

    private void aplicarRestriccionPorCodigo(Servicio servicio, String especie, SexoMascota sexo) {
        String codigo = servicio.getCodigo().trim().toUpperCase(Locale.ROOT);
        Set<String> especies = switch (codigo) {
            case "CI001", "CI002" -> Set.of("PERRO");
            case "CI003", "CI004" -> Set.of("GATO");
            case "CI006" -> Set.of("PERRO", "GATO");
            default -> ESPECIES;
        };
        if (!especies.contains(especie)) {
            throw conflicto("La especie de la mascota no es compatible con el servicio");
        }
        SexoMascota requerido = switch (codigo) {
            case "CI001", "CI003", "CI006" -> SexoMascota.HEMBRA;
            case "CI002", "CI004" -> SexoMascota.MACHO;
            default -> null;
        };
        if (requerido != null && sexo != requerido) {
            throw conflicto(sexo == SexoMascota.DESCONOCIDO
                    ? "El sexo de la mascota es necesario para este servicio"
                    : "El sexo de la mascota no es compatible con el servicio");
        }
    }

    private Set<String> especiesDe(String etiqueta) {
        return switch (etiqueta) {
            case "Perro / Gato" -> Set.of("PERRO", "GATO");
            case "Ave / Conejo" -> Set.of("AVE", "CONEJO");
            case "Todas" -> ESPECIES;
            case "Perro", "Perra" -> Set.of("PERRO");
            case "Gato", "Gata" -> Set.of("GATO");
            case "Perra / Gata" -> Set.of("PERRO", "GATO");
            default -> Set.of();
        };
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}
