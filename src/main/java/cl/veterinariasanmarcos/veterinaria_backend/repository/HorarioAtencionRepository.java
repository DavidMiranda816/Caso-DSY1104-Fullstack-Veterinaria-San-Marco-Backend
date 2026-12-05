package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.HorarioAtencion;

public interface HorarioAtencionRepository extends JpaRepository<HorarioAtencion, Long> {
    Optional<HorarioAtencion> findByDiaSemanaAndActivoTrue(Integer diaSemana);
}
