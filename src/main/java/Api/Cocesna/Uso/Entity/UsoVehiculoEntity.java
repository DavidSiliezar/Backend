package Api.Cocesna.Uso.Entity;

import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Bitacora unificada de uso de vehiculo: reemplaza "Control de uso de vehiculos" y "Control de salida / kilometraje".
 * Una fila por salida. Mientras ESTADO = 'EN_USO' el vehiculo tiene conductor(es) en vivo; al cerrar pasa a 'CERRADO'.
 */
@Data
@Entity
@Table(name = "TBL_USOVEHICULO")
public class UsoVehiculoEntity {

    public static final String EN_USO = "EN_USO";
    public static final String CERRADO = "CERRADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_USO")
    private Integer idUso;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_VEHICULO", nullable = false)
    private VehiculoEntity vehiculo;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_SITIO", nullable = false)
    private SitioEntity sitio;

    /** Texto libre de la columna "Destino / Mision" (viaje de - a). */
    @Column(name = "DESTINO_MISION", length = 300)
    private String destinoMision;

    @Column(name = "KM_SALIDA", nullable = false)
    private Integer kmSalida;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_SALIDA", nullable = false)
    private Date fechaSalida = new Date();

    /** E, 1/4, 1/2, 3/4 o F. */
    @Column(name = "NIVEL_COMBUSTIBLE_SALIDA", nullable = false, length = 3)
    private String nivelCombustibleSalida;

    @Column(name = "OBSERVACIONES_SALIDA", length = 500)
    private String observacionesSalida;

    /** Firma de autorizacion (imagen en Cloudinary), opcional. */
    @Column(name = "FIRMA_AUTORIZACION_URL", length = 500)
    private String firmaAutorizacionUrl;

    @Column(name = "KM_LLEGADA")
    private Integer kmLlegada;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_LLEGADA")
    private Date fechaLlegada;

    @Column(name = "NIVEL_COMBUSTIBLE_LLEGADA", length = 3)
    private String nivelCombustibleLlegada;

    @Column(name = "OBSERVACIONES_LLEGADA", length = 500)
    private String observacionesLlegada;

    @Column(name = "ESTADO", nullable = false, length = 10)
    private String estado = EN_USO;

    /** Usuario que registro la salida (el tecnico). */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USUARIO_REGISTRO", nullable = false)
    private UsuarioEntity usuarioRegistro;

    /** Si un administrador cerro el uso por el tecnico (olvido cerrar), queda aqui. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_CIERRE")
    private UsuarioEntity usuarioCierre;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "uso", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<UsoConductorEntity> conductores = new ArrayList<>();
}
