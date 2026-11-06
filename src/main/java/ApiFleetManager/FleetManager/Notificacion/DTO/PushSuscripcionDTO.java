package ApiFleetManager.FleetManager.Notificacion.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Suscripcion tal como la entrega el navegador (PushSubscription.toJSON()). */
@Data
public class PushSuscripcionDTO {

    @NotBlank(message = "El endpoint es obligatorio")
    @Size(max = 500, message = "El endpoint no puede superar 500 caracteres")
    private String endpoint;

    @NotBlank(message = "La clave p256dh es obligatoria")
    @Size(max = 200)
    private String p256dh;

    @NotBlank(message = "La clave auth es obligatoria")
    @Size(max = 100)
    private String auth;

    /** web | movil */
    private String plataforma;
}
