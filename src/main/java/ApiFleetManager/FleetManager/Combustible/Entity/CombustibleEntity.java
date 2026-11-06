package ApiFleetManager.FleetManager.Combustible.Entity;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;

import java.util.Date;

@Data
@Entity
@Table(name = "TBL_COMBUSTIBLE")
public class CombustibleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_COMBUSTIBLE")
    private Integer idCombustible;

    @Column(name = "GALONESTOTALES", nullable = false)
    private Double galonestotales;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHACARGA", nullable = false)
    private Date fechacarga;

    @Column(name = "COSTO", nullable = false)
    private Double costo;

    @Column(name = "IMAGENFACTURA", nullable = false, length = 250)
    private String imagenfactura;

    @Column(name = "IMAGENFACTURA_PUBLIC_ID", length = 250)
    private String imagenfacturaPublicId;

    @Column(name = "TIPOCOMBUSTIBLE", length = 30)
    private String tipocombustible;

    @Column(name = "ESTADO", length = 20)
    private String estado = "Aprobado";

    @Column(name = "MOTIVORECHAZO", length = 300)
    private String motivoRechazo;

    @Column(name = "ESTACION", length = 100)
    private String estacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_GASOLINERA")
    private ApiFleetManager.FleetManager.Gasolinera.Entity.GasolineraEntity gasolinera;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity vehiculo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO", nullable = false)
    private ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity usuario;
}
