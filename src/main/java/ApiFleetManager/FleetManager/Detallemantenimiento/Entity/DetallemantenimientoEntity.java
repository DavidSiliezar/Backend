package ApiFleetManager.FleetManager.Detallemantenimiento.Entity;

import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import ApiFleetManager.FleetManager.Servicios.Entity.ServicioEntity;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "TBL_DETALLEMANTENIMIENTO")
public class DetallemantenimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_DETALLEMANTENIMIENTO")
    private Integer idDetallemantenimiento;

    @Column(name = "CANTIDAD", nullable = false)
    private Integer cantidad;

    @Column(name = "COSTO", nullable = false)
    private Double costo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_REGISTROMANTENIMIENTO", nullable = false)
    private RegistromantenimientoEntity registroMantenimiento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_SERVICIOS", nullable = false)
    private ServicioEntity servicio;
}
