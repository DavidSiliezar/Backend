package ApiFleetManager.FleetManager.Credito.Entity;

import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Credito mensual asignado a un vehiculo. Una fila por vehiculo + tipo + periodo (YYYY-MM).
 * El credito efectivo de un mes se resuelve en CreditoService (fila del mes, herencia o valor por defecto).
 */
@Data
@Entity
@Table(name = "TBL_CREDITOVEHICULO", uniqueConstraints = {
    @UniqueConstraint(name = "UK_CREDITO", columnNames = {"FK_VEHICULO", "TIPO", "PERIODO"})
})
public class CreditoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_CREDITO")
    private Integer idCredito;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @Column(name = "TIPO", nullable = false, length = 20)
    private String tipo;

    @Column(name = "PERIODO", nullable = false, length = 7)
    private String periodo;

    @Column(name = "MONTO", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_ACTUALIZO")
    private UsuarioEntity usuarioActualizo;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_ACTUALIZACION", nullable = false)
    private Date fechaActualizacion;
}
