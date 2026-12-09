package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.veterinariasanmarcos.veterinaria_backend.model.VacunaAdministrada;
import jakarta.persistence.LockModeType;

public interface VacunaAdministradaRepository extends JpaRepository<VacunaAdministrada, Long> {

    List<VacunaAdministrada> findByAtencionIdOrderByFechaAdministracionDescIdDesc(Long atencionId);

    List<VacunaAdministrada> findByAtencionIdAndVigenteTrueOrderByFechaAdministracionDescIdDesc(
            Long atencionId);

    List<VacunaAdministrada> findByAtencionIdInOrderByAtencionIdAscFechaAdministracionDescIdDesc(
            Collection<Long> atencionIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from VacunaAdministrada v where v.id = :id")
    Optional<VacunaAdministrada> findByIdForUpdate(@Param("id") Long id);

    boolean existsByReferenciaOriginalId(Long referenciaOriginalId);

    @Query("select v from VacunaAdministrada v join fetch v.atencion a "
            + "where a.mascota.id = :mascotaId order by v.fechaAdministracion desc, v.id desc")
    List<VacunaAdministrada> findByMascotaIdOrderByFechaAdministracionDescIdDesc(
            @Param("mascotaId") Long mascotaId);

    @Query("select v from VacunaAdministrada v join fetch v.atencion a "
            + "where a.mascota.id = :mascotaId and v.vigente = true "
            + "order by v.fechaAdministracion desc, v.id desc")
    List<VacunaAdministrada> findVigentesByMascotaIdOrderByFechaAdministracionDescIdDesc(
            @Param("mascotaId") Long mascotaId);

    // Incluye dosis sin proximaDosis: pueden sustituir una programacion anterior.
    @Query("select v from VacunaAdministrada v join fetch v.atencion a "
            + "join fetch a.mascota m join fetch m.propietario p "
            + "where v.vigente = true and v.fechaAnulacion is null "
            + "and m.activo = true and p.activo = true and p.eliminado = false "
            + "and (:propietarioId is null or p.id = :propietarioId)")
    List<VacunaAdministrada> findCandidatasAviso(@Param("propietarioId") Long propietarioId);
}
