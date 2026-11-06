package ApiFleetManager.FleetManager.Notificacion.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Cambio de galonaje que un conductor hace sobre una de sus propias cargas de combustible. */
@Data
public class EdicionGalonajeDTO {

    @NotNull(message = "Los galones son obligatorios")
    @DecimalMin(value = "0.01", message = "Los galones deben ser mayores a 0")
    @DecimalMax(value = "999.99", message = "Los galones no pueden superar 999.99")
    private Double galones;

    @Size(max = 300, message = "El motivo no puede superar 300 caracteres")
    private String motivo;
}
