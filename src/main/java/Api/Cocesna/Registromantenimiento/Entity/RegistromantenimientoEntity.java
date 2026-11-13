package Api.Cocesna.Registromantenimiento.Entity;

import Api.Cocesna.Accidente.Entity.AccidenteEntity;
import Api.Cocesna.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import Api.Cocesna.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import Api.Cocesna.Prioridadmantenimiento.Entity.PrioridadmantenimientoEntity;
import Api.Cocesna.Taller.Entity.TallerEntity;
import Api.Cocesna.Tipomantenimiento.Entity.TipomantenimientoEntity;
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

    /** Hora de la cita (HH:mm, hora de El Salvador). Opcional: sin hora se asume 08:00 para los recordatorios. */
    @Column(name = "HORA_PROGRAMADA", length = 5)
    private String horaProgramada;

    /**
     * Recordatorios de ESTE mantenimiento: lista separada por comas (SEMESTRE,CUATRIMESTRE,TRIMESTRE,MES,SEMANA,DIA,HORA) o NINGUNO.
     * Null = usar los recordatorios predeterminados que se editan en la pantalla de Mantenimiento.
     */
    @Column(name = "RECORDATORIOS", length = 60)
    private String recordatorios;

    @Column(name = "IMAGEN", length = 250)
    private String imagen;

    @Column(name = "IMAGEN_PUBLIC_ID", length = 250)
    private String imagenPublicId;

    /** Imagen del reporte de lo que le hicieron al vehículo (correctivo de un solo paquete). Cloudinary. */
    @Column(name = "REPORTE_IMAGEN", length = 250)
    private String reporteImagen;

    @Column(name = "REPORTE_IMAGEN_PUBLIC_ID", length = 250)
    private String reporteImagenPublicId;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "registroMantenimiento", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<DetallemantenimientoEntity> detalles = new ArrayList<>();
}
