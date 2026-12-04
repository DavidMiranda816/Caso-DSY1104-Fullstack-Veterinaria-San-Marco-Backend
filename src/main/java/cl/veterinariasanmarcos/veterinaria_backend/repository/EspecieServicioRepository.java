package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import cl.veterinariasanmarcos.veterinaria_backend.model.EspecieServicio;

public interface EspecieServicioRepository extends JpaRepository<EspecieServicio, Long> {
    List<EspecieServicio> findByNombreIn(Collection<String> nombres);
}
