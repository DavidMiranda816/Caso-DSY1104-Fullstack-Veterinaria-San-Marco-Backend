package cl.veterinariasanmarcos.veterinaria_backend.mapper;

import org.springframework.stereotype.Component;

import cl.veterinariasanmarcos.veterinaria_backend.dto.SolicitudResponse;
import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;

@Component
public class SolicitudMapper {
    public SolicitudResponse toResponse(Solicitud solicitud) {
        return SolicitudResponse.builder()
                .id(solicitud.getId())
                .tipo("CITA")
                .clienteId(solicitud.getCliente().getId())
                .clienteNombre(solicitud.getCliente().getNombre())
                .clienteCorreo(solicitud.getCliente().getCorreo())
                .mascotaId(solicitud.getMascotaRelacionada() == null ? null : solicitud.getMascotaRelacionada().getId())
                .mascota(solicitud.getMascota())
                .servicioId(solicitud.getServicio() == null ? null : solicitud.getServicio().getId())
                .servicio(solicitud.getServicioNombreHistorico())
                .precioHistorico(solicitud.getPrecioHistorico())
                .duracionReservadaMinutos(solicitud.getDuracionReservadaMinutos())
                .motivo(solicitud.getMotivo())
                .fechaHora(solicitud.getFechaHora())
                .fechaHoraFin(solicitud.getFechaHoraFin())
                .fechaCreacion(solicitud.getFechaCreacion())
                .estado(solicitud.getEstado())
                .origen(solicitud.getServicio() == null ? "HISTORICA" : "NUEVA")
                .build();
    }
}
