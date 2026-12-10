package cl.veterinariasanmarcos.veterinaria_backend.dto;

import java.time.LocalDate;

public record AvisoVacunacionResponse(
        Long mascotaId,
        String nombreMascota,
        Long vacunaId,
        String nombreVacuna,
        LocalDate fechaAdministracion,
        LocalDate proximaDosis,
        long diasRestantes,
        EstadoAvisoVacunacion estado) {
}
