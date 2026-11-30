package cl.veterinariasanmarcos.veterinaria_backend.model;

public enum EstadoSolicitud {
    PENDIENTE,
    CONFIRMADA,
    REPROGRAMADA,
    COMPLETADA,
    CANCELADA;

    public boolean permite(EstadoSolicitud destino) {
        if (destino == null) {
            return false;
        }
        return switch (this) {
            case PENDIENTE -> destino == CONFIRMADA || destino == REPROGRAMADA || destino == CANCELADA;
            case CONFIRMADA -> destino == REPROGRAMADA || destino == COMPLETADA || destino == CANCELADA;
            case REPROGRAMADA -> destino == CONFIRMADA || destino == CANCELADA;
            case COMPLETADA, CANCELADA -> false;
        };
    }
}
