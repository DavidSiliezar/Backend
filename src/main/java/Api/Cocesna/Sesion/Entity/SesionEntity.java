package Api.Cocesna.Sesion.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Data;

import java.util.Date;

@Data
@Entity
@Table(name = "TBL_SESION", indexes = {
        @Index(name = "IDX_SESION_USUARIO", columnList = "FK_USUARIO"),
        @Index(name = "IDX_SESION_ACTIVA", columnList = "ACTIVA, FECHA_ULTIMA_ACTIVIDAD")
})
public class SesionEntity {

    @Id
    @Column(name = "ID_SESION", nullable = false, length = 36)
    private String idSesion;

    @Column(name = "FK_USUARIO", nullable = false)
    private Integer idUsuario;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_INICIO", nullable = false)
    private Date fechaInicio;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_ULTIMA_ACTIVIDAD", nullable = false)
    private Date fechaUltimaActividad;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_EXPIRA", nullable = false)
    private Date fechaExpira;

    @Column(name = "ACTIVA", nullable = false)
    private Integer activa = 1;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_CIERRE")
    private Date fechaCierre;

    @Column(name = "MOTIVO_CIERRE", length = 30)
    private String motivoCierre;

    @Column(name = "PLATAFORMA", length = 20)
    private String plataforma;

    @Column(name = "IP", length = 60)
    private String ip;

    @Column(name = "AGENTE", length = 250)
    private String agente;
}
