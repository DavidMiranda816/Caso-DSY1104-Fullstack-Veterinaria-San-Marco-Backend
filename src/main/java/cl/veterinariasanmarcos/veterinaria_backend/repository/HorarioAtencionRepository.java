package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.veterinariasanmarcos.veterinaria_backend.model.HorarioAtencion;
import jakarta.persistence.LockModeType;

public interface HorarioAtencionRepository extends JpaRepository<HorarioAtencion, Long> {
    Optional<HorarioAtencion> findByDiaSemanaAndActivoTrue(Integer diaSemana);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HorarioAtencion h where h.diaSemana = :diaSemana and h.activo = true")
    Optional<HorarioAtencion> findByDiaSemanaAndActivoTrueForUpdate(@Param("diaSemana") Integer diaSemana);
}
