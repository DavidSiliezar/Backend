package ApiFleetManager.FleetManager.Notificacion.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Solicitud de creditos de combustible que hace un conductor. Debe indicar un monto o
 * una cantidad de galones (o ambos); no depende del saldo ni del galonaje que ya tenga.
 */
@Data
public class SolicitudCreditoDTO {

    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0")
    @DecimalMax(value = "99999.99", message = "El monto no puede superar 99,999.99")
    private Double monto;

    @DecimalMin(value = "0.01", message = "Los galones deben ser mayores a 0")
    @DecimalMax(value = "9999.99", message = "Los galones no pueden superar 9,999.99")
    private Double galones;

    @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
    private String motivo;
}
