package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.model.Servicio;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    List<Servicio> findAllByActivoTrueOrderByCategoriaNombreAscNombreAsc();
    Optional<Servicio> findByIdAndActivoTrue(Long id);
    boolean existsByCodigoIgnoreCase(String codigo);
    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
}
