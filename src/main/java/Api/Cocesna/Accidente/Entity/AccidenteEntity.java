package Api.Cocesna.Accidente.Entity;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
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
@Table(name = "TBL_ACCIDENTE", indexes = {
    @Index(name = "idx_accidente_fecha", columnList = "FECHAACCIDENTE"),
    @Index(name = "idx_accidente_asignacion", columnList = "FK_ASIGNACION")
})
public class AccidenteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_ACCIDENTE")
    private Integer idAccidente;

    @Temporal(TemporalType.DATE)
    @Column(name = "FECHAACCIDENTE", nullable = false)
    private Date fechaaccidente;

    @Column(name = "LUGAR", nullable = false, length = 200)
    private String lugar;

    @Column(name = "DESCRIPCION", length = 500)
    private String descripcion;

    @Column(name = "IMAGEN", length = 250)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 250)
    private String imagenPublicId;

    @Column(name = "GRAVEDAD", nullable = false, length = 50)
    private String gravedad;

    @Column(name = "ASEGURADORA", nullable = false, length = 100)
    private String aseguradora;

    @Column(name = "POLIZA", nullable = false, length = 100, unique = true)
    private String poliza;

    @Column(name = "ESTADO", nullable = false, length = 50)
    private String estado;

    /** Legado: ya no hay vehiculo asignado. Solo los accidentes antiguos la conservan. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_ASIGNACION")
    private AsignacionvehiculoEntity asignacion;

    /** Vehiculo del accidente (directo, sin pasar por la asignacion). */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO")
    private VehiculoEntity vehiculo;

    /** Conductor que reporto o iba al mando. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO")
    private UsuarioEntity usuario;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "accidente", fetch = FetchType.LAZY)
    private List<RegistromantenimientoEntity> registrosMantenimiento = new ArrayList<>();
}


