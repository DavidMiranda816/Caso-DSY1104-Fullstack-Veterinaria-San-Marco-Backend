package cl.veterinariasanmarcos.veterinaria_backend.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import cl.veterinariasanmarcos.veterinaria_backend.dto.EspecieMascotaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.dto.MascotaResponse;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieMascota;
import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;

@Component
public class MascotaMapper {
    public MascotaResponse toResponse(Mascota mascota) {
        var propietario = mascota.getPropietario();
        var especie = mascota.getEspecie();
        return MascotaResponse.builder()
                .id(mascota.getId())
                .propietarioId(propietario.getId())
                .propietarioNombre(propietario.getNombre())
                .propietarioCorreo(propietario.getCorreo())
                .nombre(mascota.getNombre())
                .especieId(especie.getId())
                .especie(especie.getCodigo())
                .raza(mascota.getRaza())
                .sexo(mascota.getSexo())
                .fechaNacimiento(mascota.getFechaNacimiento())
                .pesoKg(mascota.getPesoKg())
                .numeroMicrochip(mascota.getNumeroMicrochip())
                .activo(mascota.getActivo())
                .fechaCreacion(mascota.getFechaCreacion())
                .fechaActualizacion(mascota.getFechaActualizacion())
                .version(mascota.getVersion())
                .build();
    }

    public List<EspecieMascotaResponse> toEspecieResponses(List<EspecieMascota> especies) {
        return especies.stream().map(e -> new EspecieMascotaResponse(e.getId(), e.getCodigo())).toList();
    }
}
