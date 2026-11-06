package ApiFleetManager.FleetManager.Notificacion.Entity;

import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Aviso dirigido a un usuario concreto (una fila por destinatario, para que cada uno
 * tenga su propio estado de lectura). Hoy se generan cuando un conductor edita el galonaje
 * de una carga de combustible o solicita creditos de combustible.
 */
@Data
@Entity
@Table(name = "TBL_NOTIFICACION", indexes = {
    @Index(name = "idx_notificacion_destino", columnList = "FK_USUARIO_DESTINO")
})
public class NotificacionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_NOTIFICACION")
    private Integer idNotificacion;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_DESTINO", nullable = false)
    private UsuarioEntity destino;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "FK_USUARIO_ORIGEN")
    private UsuarioEntity origen;

    /** EDICION_GALONAJE o SOLICITUD_CREDITO. */
    @Column(name = "TIPO", nullable = false, length = 40)
    private String tipo;

    @Column(name = "TITULO", nullable = false, length = 120)
    private String titulo;

    @Column(name = "MENSAJE", nullable = false, length = 1000)
    private String mensaje;

    /** Id del registro relacionado (p. ej. la carga de combustible editada). */
    @Column(name = "ID_REFERENCIA")
    private Integer idReferencia;

    @Column(name = "LEIDA", nullable = false)
    private Integer leida = 0;

    @Column(name = "FECHA", nullable = false)
    private LocalDateTime fecha;
}
