package cl.veterinariasanmarcos.veterinaria_backend.model;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "servicios")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Servicio {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 10)
    private String codigo;
    @Column(nullable = false, length = 200)
    private String nombre;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private CategoriaServicio categoria;
    @ManyToMany
    @JoinTable(name = "servicio_especies", joinColumns = @JoinColumn(name = "servicio_id"), inverseJoinColumns = @JoinColumn(name = "especie_id"))
    @Builder.Default
    private Set<EspecieServicio> especies = new LinkedHashSet<>();
    @Column(name = "duracion_minutos", nullable = false)
    private Integer duracionMinutos;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;
    @Column(length = 1000)
    private String observaciones;
    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;
    @Column(name = "requiere_coordinacion", nullable = false)
    @Builder.Default
    private Boolean requiereCoordinacion = false;
}
