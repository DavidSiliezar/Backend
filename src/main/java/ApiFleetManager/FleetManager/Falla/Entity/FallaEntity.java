package ApiFleetManager.FleetManager.Falla.Entity;

import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

/** Falla mecanica/electrica reportada por un conductor sobre uno de sus vehiculos asignados. */
@Data
@Entity
@Table(name = "TBL_FALLA", indexes = {
    @Index(name = "idx_falla_vehiculo", columnList = "FK_VEHICULO"),
    @Index(name = "idx_falla_estado", columnList = "ESTADO")
})
public class FallaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_FALLA")
    private Integer idFalla;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    /** Conductor que reporta (queda nulo si el usuario se elimina). */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO")
    private UsuarioEntity usuario;

    @Column(name = "CATEGORIA", nullable = false, length = 30)
    private String categoria;

    @Column(name = "GRAVEDAD", nullable = false, length = 20)
    private String gravedad;

    @Column(name = "DESCRIPCION", nullable = false, length = 1000)
    private String descripcion;

    @Column(name = "KILOMETRAJE")
    private Double kilometraje;

    @Column(name = "IMAGEN", length = 500)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 250)
    private String imagenPublicId;

    @Column(name = "ESTADO", nullable = false, length = 20)
    private String estado;

    @Column(name = "NOTA_RESOLUCION", length = 1000)
    private String notaResolucion;

    /** Admin/tecnico que atendio la falla por ultima vez. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_RESPONSABLE")
    private UsuarioEntity responsable;

    @Column(name = "FECHA_REPORTE", nullable = false)
    private LocalDateTime fechaReporte;

    @Column(name = "FECHA_ACTUALIZACION")
    private LocalDateTime fechaActualizacion;
}
