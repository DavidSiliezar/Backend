package Api.Cocesna.Notificacion.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SolicitudCreditoDTO {

    @NotNull(message = "Indica la cantidad de galones que necesitas")
    @DecimalMin(value = "0.01", message = "Los galones deben ser mayores a 0")
    @DecimalMax(value = "9999.99", message = "Los galones no pueden superar 9,999.99")
    private Double galones;

    @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
    private String motivo;
}
