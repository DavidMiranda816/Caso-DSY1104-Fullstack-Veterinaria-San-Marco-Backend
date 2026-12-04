package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.Mascota;

public interface MascotaRepository extends JpaRepository<Mascota, Long> {
    List<Mascota> findAllByActivoTrueOrderByNombreAscIdAsc();
    List<Mascota> findAllByOrderByNombreAscIdAsc();
    List<Mascota> findAllByPropietarioIdAndActivoTrueOrderByNombreAscIdAsc(Long propietarioId);
    List<Mascota> findAllByPropietarioIdOrderByNombreAscIdAsc(Long propietarioId);
    Optional<Mascota> findByIdAndPropietarioId(Long id, Long propietarioId);
    boolean existsByNumeroMicrochip(String numeroMicrochip);
    boolean existsByNumeroMicrochipAndIdNot(String numeroMicrochip, Long id);
}
