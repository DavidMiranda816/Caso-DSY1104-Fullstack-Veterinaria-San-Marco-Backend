package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.Solicitud;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {
    List<Solicitud> findAllByOrderByFechaHoraAscIdAsc();

    List<Solicitud> findByFechaCreacionGreaterThanEqual(LocalDateTime desde);

    List<Solicitud> findByFechaCreacionLessThan(LocalDateTime hastaExclusivo);

    List<Solicitud> findByFechaCreacionGreaterThanEqualAndFechaCreacionLessThan(
            LocalDateTime desde, LocalDateTime hastaExclusivo);

    List<Solicitud> findByClienteIdOrderByFechaHoraAscIdAsc(Long clienteId);

    Optional<Solicitud> findByIdAndClienteId(Long id, Long clienteId);
}
