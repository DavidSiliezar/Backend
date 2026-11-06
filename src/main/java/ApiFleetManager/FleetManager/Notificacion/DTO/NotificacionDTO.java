package ApiFleetManager.FleetManager.Notificacion.DTO;

import lombok.Data;

import java.util.Date;

@Data
public class NotificacionDTO {
    private Integer idNotificacion;
    private String tipo;
    private String titulo;
    private String mensaje;
    private String url;
    private Boolean leida;
    private Date fechaCreacion;
}
