package ApiFleetManager.FleetManager.Prioridadmantenimiento.Entity;

import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_PRIORIDADMANTENIMIENTO")
public class PrioridadmantenimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_PRIORIDAD")
    private Integer idPrioridad;

    @Column(name = "NOMBREPRIORIDAD", nullable = false, unique = true, length = 20)
    private String nombreprioridad;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "prioridad", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> registros = new ArrayList<>();
}
