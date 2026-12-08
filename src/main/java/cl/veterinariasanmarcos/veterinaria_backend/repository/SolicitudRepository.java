package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;
import jakarta.persistence.LockModeType;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {
    List<Solicitud> findAllByOrderByFechaHoraAscIdAsc();

    List<Solicitud> findByFechaCreacionGreaterThanEqual(LocalDateTime desde);

    List<Solicitud> findByFechaCreacionLessThan(LocalDateTime hastaExclusivo);

    List<Solicitud> findByFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(
            LocalDateTime desde, LocalDateTime hastaExclusivo);

    List<Solicitud> findByClienteIdOrderByFechaHoraAscIdAsc(Long clienteId);

    Optional<Solicitud> findByIdAndClienteId(Long id, Long clienteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Solicitud s where s.id = :id")
    Optional<Solicitud> findByIdForUpdate(@Param("id") Long id);

    @Query("select s from Solicitud s where s.estado in "
            + "(cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.PENDIENTE, "
            + "cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.CONFIRMADA, "
            + "cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.REPROGRAMADA) "
            + "and s.fechaHora >= :inicioDia and s.fechaHora < :finDia order by s.fechaHora asc, s.id asc")
    List<Solicitud> findOcupantesDelDia(@Param("inicioDia") java.time.LocalDateTime inicioDia,
            @Param("finDia") java.time.LocalDateTime finDia);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Solicitud s where s.estado in "
            + "(cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.PENDIENTE, "
            + "cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.CONFIRMADA, "
            + "cl.veterinariasanmarcos.veterinaria_backend.model.EstadoSolicitud.REPROGRAMADA) "
            + "and s.fechaHora >= :inicioDia and s.fechaHora < :finDia order by s.fechaHora asc, s.id asc")
    List<Solicitud> findOcupantesDelDiaForUpdate(@Param("inicioDia") java.time.LocalDateTime inicioDia,
            @Param("finDia") java.time.LocalDateTime finDia);
}
