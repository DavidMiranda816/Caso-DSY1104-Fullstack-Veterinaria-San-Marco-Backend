package cl.veterinariasanmarcos.veterinaria_backend.repository;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.Compra;

public interface CompraRepository extends JpaRepository<Compra, Long> {
    java.util.Optional<Compra> findByUsuarioIdAndClaveSolicitud(Long usuarioId, String claveSolicitud);
    List<Compra> findAllByOrderByFechaDescIdDesc();
    List<Compra> findByUsuarioIdOrderByFechaDescIdDesc(Long usuarioId);
    java.util.Optional<Compra> findByIdAndUsuarioId(Long id, Long usuarioId);

    List<Compra> findByFechaGreaterThanEqual(LocalDateTime desde);

    List<Compra> findByFechaLessThan(LocalDateTime hastaExclusivo);

    List<Compra> findByFechaGreaterThanEqualAndFechaLessThan(
            LocalDateTime desde, LocalDateTime hastaExclusivo);
}
