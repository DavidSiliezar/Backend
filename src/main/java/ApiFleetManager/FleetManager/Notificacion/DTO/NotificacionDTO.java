package ApiFleetManager.FleetManager.Notificacion.DTO;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NotificacionDTO {
    private Integer idNotificacion;
    private String tipo;
    private String titulo;
    private String mensaje;
    private Integer idReferencia;
    private boolean leida;
    private LocalDateTime fecha;
    private Integer fkUsuarioOrigen;
    private String nombreOrigen;
}
