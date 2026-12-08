package cl.veterinariasanmarcos.veterinaria_backend.repository;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.veterinariasanmarcos.veterinaria_backend.model.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> buscarParaCompra(@Param("id") Long id);

    List<Producto> findByStockLessThanEqualOrderByStockAscIdAsc(Integer stockMaximo);
}
