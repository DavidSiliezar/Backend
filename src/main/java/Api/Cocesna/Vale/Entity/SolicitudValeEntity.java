package Api.Cocesna.Vale.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Solicitud de vales de combustible: una lista de placas con la cantidad de vales (de 5, 10 y 20) que necesita cada una.
 * Un Administrador la acepta, firma el vale y puede indicar que lo reciba otra persona distinta de quien lo solicito.
 */
@Data
@Entity
@Table(name = "TBL_SOLICITUDVALE")
public class SolicitudValeEntity {

    public static final String PENDIENTE = "Pendiente";
    public static final String APROBADA = "Aprobada";
    public static final String RECHAZADA = "Rechazada";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_SOLICITUDVALE")
    private Integer idSolicitudVale;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USUARIO_SOLICITA", nullable = false)
    private UsuarioEntity solicitante;

    @Column(name = "MOTIVO", length = 500)
    private String motivo;

    /** Suma de los vales de todas las placas, en dolares. */
    @Column(name = "TOTAL", nullable = false, precision = 10, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "ESTADO", nullable = false, length = 20)
    private String estado = PENDIENTE;

    @Column(name = "RESPUESTA", length = 500)
    private String respuesta;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_RESUELVE")
    private UsuarioEntity resolvio;

    /** Persona que recibe los vales fisicos; si es nula los recibe quien los solicito. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_ENTREGA")
    private UsuarioEntity entregarA;

    /** Firma digital de quien aprueba (imagen en Cloudinary). */
    @Column(name = "FIRMA_URL", length = 500)
    private String firmaUrl;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_SOLICITUD", nullable = false)
    private Date fechaSolicitud = new Date();

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_RESOLUCION")
    private Date fechaResolucion;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("idDetalle ASC")
    private List<SolicitudValeDetalleEntity> detalles = new ArrayList<>();
}
