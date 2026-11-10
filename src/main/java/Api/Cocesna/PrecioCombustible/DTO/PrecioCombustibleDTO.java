package Api.Cocesna.PrecioCombustible.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

@Data
public class PrecioCombustibleDTO {

    @NotBlank(message = "El tipo de combustible es obligatorio")
    private String tipoCombustible;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01", message = "El precio debe ser mayor a 0")
    @DecimalMax(value = "99.999", message = "El precio no puede superar 99.999")
    private BigDecimal precio;

    private String actualizadoPor;
    private Date fechaActualizacion;
}
