package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import cl.veterinariasanmarcos.veterinaria_backend.model.MedicamentoIndicado;
import jakarta.persistence.LockModeType;

public interface MedicamentoIndicadoRepository extends JpaRepository<MedicamentoIndicado, Long> {

    List<MedicamentoIndicado> findByAtencionIdOrderByIdAsc(Long atencionId);

    List<MedicamentoIndicado> findByAtencionIdAndVigenteTrueOrderByIdAsc(Long atencionId);

    List<MedicamentoIndicado> findByAtencionIdInOrderByAtencionIdAscIdAsc(Collection<Long> atencionIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MedicamentoIndicado m where m.id = :id")
    Optional<MedicamentoIndicado> findByIdForUpdate(@Param("id") Long id);

    boolean existsByReferenciaOriginalId(Long referenciaOriginalId);

}
