package cl.veterinariasanmarcos.veterinaria_backend.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "especies_servicio")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EspecieServicio {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 100)
    private String nombre;
}
