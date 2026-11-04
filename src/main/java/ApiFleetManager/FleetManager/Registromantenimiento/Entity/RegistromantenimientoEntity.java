package ApiFleetManager.FleetManager.Registromantenimiento.Entity;

import ApiFleetManager.FleetManager.Accidente.Entity.AccidenteEntity;
import ApiFleetManager.FleetManager.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import ApiFleetManager.FleetManager.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import ApiFleetManager.FleetManager.Prioridadmantenimiento.Entity.PrioridadmantenimientoEntity;
import ApiFleetManager.FleetManager.Taller.Entity.TallerEntity;
import ApiFleetManager.FleetManager.Tipomantenimiento.Entity.TipomantenimientoEntity;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
@Entity
@Table(name = "TBL_REGISTROMANTENIMIENTO", indexes = {
    @Index(name = "idx_mantenimiento_fecha", columnList = "FECHAENTRADA"),
    @Index(name = "idx_mantenimiento_vehiculo", columnList = "FK_VEHICULO")
})
public class RegistromantenimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_REGISTROMANTENIMIENTO")
    private Integer idRegistromantenimiento;

    @Temporal(TemporalType.DATE)
    @Column(name = "FECHAENTRADA", nullable = false)
    private Date fechaentrada;

    @Temporal(TemporalType.DATE)
    @Column(name = "FECHASALIDA")
    private Date fechasalida;

    @Column(name = "OBSERVACIONES", length = 500)
    private String observaciones;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_ESTADOMANTENIMIENTO", nullable = false)
    private EstadomantenimientoEntity estadoMantenimiento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_PRIORIDAD", nullable = false)
    private PrioridadmantenimientoEntity prioridad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_TALLER", nullable = false)
    private TallerEntity taller;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_TIPOMANTENIMIENTO", nullable = false)
    private TipomantenimientoEntity tipoMantenimiento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_ACCIDENTE")
    private AccidenteEntity accidente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_RESPONSABLE")
    private UsuarioEntity responsable;

    @Column(name = "IMAGEN", length = 250)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 250)
    private String imagenPublicId;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "registroMantenimiento", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<DetallemantenimientoEntity> detalles = new ArrayList<>();
}
