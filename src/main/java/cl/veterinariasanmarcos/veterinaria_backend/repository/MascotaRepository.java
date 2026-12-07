package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;
import jakarta.persistence.LockModeType;

public interface MascotaRepository extends JpaRepository<Mascota, Long> {
    List<Mascota> findAllByActivoTrueOrderByNombreAscIdAsc();
    List<Mascota> findAllByOrderByNombreAscIdAsc();
    List<Mascota> findAllByPropietarioIdAndActivoTrueOrderByNombreAscIdAsc(Long propietarioId);
    List<Mascota> findAllByPropietarioIdOrderByNombreAscIdAsc(Long propietarioId);
    Optional<Mascota> findByIdAndPropietarioId(Long id, Long propietarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Mascota m where m.id = :id and m.propietario.id = :propietarioId")
    Optional<Mascota> findByIdAndPropietarioIdForUpdate(@Param("id") Long id,
            @Param("propietarioId") Long propietarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Mascota m where m.id = :id")
    Optional<Mascota> findByIdForUpdate(@Param("id") Long id);
    boolean existsByNumeroMicrochip(String numeroMicrochip);
    boolean existsByNumeroMicrochipAndIdNot(String numeroMicrochip, Long id);
}
