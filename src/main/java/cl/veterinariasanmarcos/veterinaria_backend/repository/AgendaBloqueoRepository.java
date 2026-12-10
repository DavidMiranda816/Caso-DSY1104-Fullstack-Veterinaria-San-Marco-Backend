package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.veterinariasanmarcos.veterinaria_backend.model.AgendaBloqueo;
import jakarta.persistence.LockModeType;

public interface AgendaBloqueoRepository extends JpaRepository<AgendaBloqueo, Byte> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AgendaBloqueo a where a.id = :id")
    Optional<AgendaBloqueo> findByIdForUpdate(@Param("id") Byte id);
}
