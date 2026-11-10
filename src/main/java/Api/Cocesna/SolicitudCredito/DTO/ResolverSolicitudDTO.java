package Api.Cocesna.SolicitudCredito.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/** Aprobar: monto que se suma al credito de combustible del mes. Rechazar: solo la respuesta. */
@Data
public class ResolverSolicitudDTO {

    @DecimalMin(value = "0.01", message = "El monto aprobado debe ser mayor a 0")
    @DecimalMax(value = "99999.99", message = "El monto aprobado no puede superar 99,999.99")
    private BigDecimal montoAprobado;

    @Size(max = 500, message = "La respuesta no puede superar 500 caracteres")
    private String respuesta;
}
