package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;
import jakarta.persistence.LockModeType;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    List<Servicio> findAllByActivoTrueOrderByCategoriaNombreAscNombreAsc();
    Optional<Servicio> findByIdAndActivoTrue(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Servicio s where s.id = :id and s.activo = true")
    Optional<Servicio> findByIdAndActivoTrueForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Servicio s where s.id = :id")
    Optional<Servicio> findByIdForUpdate(@Param("id") Long id);
    boolean existsByCodigoIgnoreCase(String codigo);
    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}
