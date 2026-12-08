package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.veterinariasanmarcos.veterinaria_backend.model.AtencionClinica;
import jakarta.persistence.LockModeType;

public interface AtencionClinicaRepository extends JpaRepository<AtencionClinica, Long> {

    @EntityGraph(attributePaths = { "mascota", "solicitud", "registradoPor", "actualizadoPor" })
    @Query("select a from AtencionClinica a where a.mascota.id = :mascotaId "
            + "order by a.fechaAtencion desc, a.id desc")
    List<AtencionClinica> findByMascotaIdOrderByFechaAtencionDescIdDesc(@Param("mascotaId") Long mascotaId);

    @EntityGraph(attributePaths = { "mascota", "solicitud", "registradoPor", "actualizadoPor" })
    @Query("select a from AtencionClinica a where a.mascota.propietario.id = :propietarioId "
            + "order by a.fechaAtencion desc, a.id desc")
    List<AtencionClinica> findByMascotaPropietarioIdOrderByFechaAtencionDescIdDesc(
            @Param("propietarioId") Long propietarioId);

    @EntityGraph(attributePaths = { "mascota", "solicitud", "registradoPor", "actualizadoPor" })
    @Query("select a from AtencionClinica a where a.id = :id")
    Optional<AtencionClinica> findByIdWithRelations(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AtencionClinica a where a.id = :id")
    Optional<AtencionClinica> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySolicitudId(Long solicitudId);

    Optional<AtencionClinica> findBySolicitudId(Long solicitudId);
}
