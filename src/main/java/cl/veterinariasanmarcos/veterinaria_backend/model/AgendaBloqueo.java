package cl.veterinariasanmarcos.veterinaria_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "agenda_bloqueo")
@Getter
@NoArgsConstructor
public class AgendaBloqueo {
    @Id
    @Column(nullable = false)
    private Byte id;
}
