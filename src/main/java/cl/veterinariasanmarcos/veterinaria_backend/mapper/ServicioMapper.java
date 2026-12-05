package cl.veterinariasanmarcos.veterinaria_backend.mapper;

import java.util.Comparator;
import cl.veterinariasanmarcos.veterinaria_backend.dto.ServicioResponse;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import org.springframework.stereotype.Component;

@Component
public class ServicioMapper {
    public ServicioResponse toResponse(Servicio s) {
        return ServicioResponse.builder().id(s.getId()).codigo(s.getCodigo()).nombre(s.getNombre())
                .categoria(s.getCategoria().getNombre())
                .especies(s.getEspecies().stream().map(e -> e.getNombre()).sorted(Comparator.naturalOrder()).toList())
                .duracionMinutos(s.getDuracionMinutos()).precio(s.getPrecio())
                .observaciones(s.getObservaciones()).activo(s.getActivo())
                .requiereCoordinacion(Boolean.TRUE.equals(s.getRequiereCoordinacion())).build();
    }
}
