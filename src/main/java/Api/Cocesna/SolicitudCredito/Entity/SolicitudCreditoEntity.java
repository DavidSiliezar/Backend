package Api.Cocesna.SolicitudCredito.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.Date;

/** Solicitud de creditos de combustible hecha por un conductor desde la app. */
@Data
@Entity
@Table(name = "TBL_SOLICITUDCREDITO")
public class SolicitudCreditoEntity {

    public static final String PENDIENTE = "Pendiente";
    public static final String APROBADA = "Aprobada";
    public static final String RECHAZADA = "Rechazada";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_SOLICITUD")
    private Integer idSolicitud;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USUARIO", nullable = false)
    private UsuarioEntity conductor;

    /** Vehiculo asignado al conductor al momento de pedir (puede no tener). */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_VEHICULO")
    private VehiculoEntity vehiculo;

    @Column(name = "MONTO", precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "GALONES", precision = 7, scale = 2)
    private BigDecimal galones;

    @Column(name = "MOTIVO", length = 500)
    private String motivo;

    @Column(name = "ESTADO", nullable = false, length = 20)
    private String estado = PENDIENTE;

    @Column(name = "MONTO_APROBADO", precision = 10, scale = 2)
    private BigDecimal montoAprobado;

    @Column(name = "RESPUESTA", length = 500)
    private String respuesta;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_RESOLVIO")
    private UsuarioEntity resolvio;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_SOLICITUD", nullable = false)
    private Date fechaSolicitud = new Date();

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_RESOLUCION")
    private Date fechaResolucion;
}
