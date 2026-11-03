package ApiFleetManager.FleetManager.Servicios.Entity;

import ApiFleetManager.FleetManager.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_SERVICIOS")
public class ServicioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_SERVICIO")
    private Integer idServicio;

    @Column(name = "NOMBREMANTENIMIENTO", nullable = false, unique = true, length = 100)
    private String nombremantenimiento;

    @Column(name = "COSTO", nullable = false)
    private Double costo;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "servicio", fetch = FetchType.LAZY)
    private List<DetallemantenimientoEntity> detalles = new ArrayList<>();
}
