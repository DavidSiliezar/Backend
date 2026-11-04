package ApiFleetManager.FleetManager.Credito.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreditoRequestDTO {

    @NotNull(message = "El monto del crédito es obligatorio")
    @DecimalMin(value = "0.00", message = "El monto no puede ser negativo")
    @DecimalMax(value = "999999.99", message = "El monto no puede superar 999,999.99")
    @Digits(integer = 6, fraction = 2, message = "El monto admite como máximo 6 enteros y 2 decimales")
    private BigDecimal monto;
}
