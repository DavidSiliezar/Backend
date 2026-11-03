package ApiFleetManager.FleetManager.Asignacionvehiculo.Entity;

import ApiFleetManager.FleetManager.Accidente.Entity.AccidenteEntity;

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
@Table(name = "TBL_ASIGNACIONVEHICULO")
public class AsignacionvehiculoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_ASIGNACION")
    private Integer idAsignacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO", nullable = false)
    private UsuarioEntity usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @Temporal(TemporalType.DATE)
    @Column(name = "FECHAASIGNACION", nullable = false)
    private Date fechaasignacion;

    @Column(name = "OBSERVACIONES", length = 300)
    private String observaciones;

    @Column(name = "PRESUPUESTOMENSUAL")
    private Double presupuestoMensual;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "asignacion", fetch = FetchType.LAZY)
    private List<AccidenteEntity> accidentes = new ArrayList<>();


}
