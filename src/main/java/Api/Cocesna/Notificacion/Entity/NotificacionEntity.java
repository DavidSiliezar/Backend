package Api.Cocesna.Notificacion.Entity;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.Date;

/** Notificacion en la bandeja de un usuario (campanita web y movil). */
@Data
@Entity
@Table(name = "TBL_NOTIFICACION", indexes = {
        @Index(name = "IDX_NOTIFICACION_USUARIO", columnList = "FK_USUARIO, LEIDA, FECHA_CREACION")
})
public class NotificacionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_NOTIFICACION")
    private Integer idNotificacion;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USUARIO", nullable = false)
    private UsuarioEntity usuario;

    /** MANTENIMIENTO_PROGRAMADO, MANTENIMIENTO_RECORDATORIO, MANTENIMIENTO_VENCIDO, SISTEMA... */
    @Column(name = "TIPO", nullable = false, length = 30)
    private String tipo;

    @Column(name = "TITULO", nullable = false, length = 120)
    private String titulo;

    @Column(name = "MENSAJE", nullable = false, length = 500)
    private String mensaje;

    @Column(name = "URL", length = 250)
    private String url;

    /** 1 = leida. */
    @Column(name = "LEIDA", nullable = false)
    private Integer leida = 0;

    /** Evita enviar dos veces el mismo aviso (p. ej. MANT-12-d3-5). Puede ser null. */
    @Column(name = "CLAVE_UNICA", length = 120, unique = true)
    private String claveUnica;

    /**
     * 1 = el usuario la eliminó de su bandeja. Se conserva la fila (borrado lógico) para que un recordatorio
     * ya eliminado no se vuelva a enviar; una limpieza periódica la borra de verdad.
     */
    @Column(name = "ELIMINADA", nullable = false)
    private Integer eliminada = 0;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CREACION", nullable = false)
    private Date fechaCreacion = new Date();
}
