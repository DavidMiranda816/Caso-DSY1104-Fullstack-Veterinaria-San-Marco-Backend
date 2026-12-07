package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    List<Producto> findByStockLessThanEqualOrderByStockAscIdAsc(Integer stockMaximo);
}
