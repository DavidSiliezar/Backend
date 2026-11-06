package ApiFleetManager.FleetManager.Notificacion.Entity;

import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.Date;

/** Navegador o dispositivo suscrito a notificaciones push del sistema (Web Push / VAPID). */
@Data
@Entity
@Table(name = "TBL_PUSH_SUSCRIPCION", indexes = {
        @Index(name = "IDX_PUSH_USUARIO", columnList = "FK_USUARIO")
})
public class PushSuscripcionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_SUSCRIPCION")
    private Integer idSuscripcion;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FK_USUARIO", nullable = false)
    private UsuarioEntity usuario;

    @Column(name = "ENDPOINT", nullable = false, unique = true, length = 500)
    private String endpoint;

    @Column(name = "P256DH", nullable = false, length = 200)
    private String p256dh;

    @Column(name = "AUTH", nullable = false, length = 100)
    private String auth;

    /** web | movil */
    @Column(name = "PLATAFORMA", length = 20)
    private String plataforma;

    @Column(name = "AGENTE", length = 250)
    private String agente;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CREACION", nullable = false)
    private Date fechaCreacion = new Date();
}
