package Api.Cocesna.Notificacion.Entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.Date;

/** Ajuste editable de los recordatorios (clave/valor): avisos de mantenimiento y mínimo de crédito de combustible. */
@Data
@Entity
@Table(name = "TBL_CONFIG_RECORDATORIO")
public class ConfigRecordatorioEntity {

    @Id
    @Column(name = "CLAVE", length = 40)
    private String clave;

    @Column(name = "VALOR", nullable = false, length = 200)
    private String valor;

    @Column(name = "FK_USUARIO_ACTUALIZO")
    private Integer idUsuarioActualizo;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "FECHA_ACTUALIZACION", nullable = false)
    private Date fechaActualizacion = new Date();
}
