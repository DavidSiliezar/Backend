package Api.Cocesna.Vale.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/** Una placa con su cantidad de vales. {@code total} es opcional al pedir: si viene debe coincidir con la suma. */
@Data
public class ValeLineaDTO {

    @NotNull(message = "Indica el vehículo de cada línea")
    private Integer idVehiculo;

    @NotNull(message = "Indica la cantidad de vales de 5 (puede ser 0)")
    @Min(value = 0, message = "La cantidad de vales de 5 no puede ser negativa")
    @Max(value = 99, message = "No se pueden pedir más de 99 vales de 5 por placa")
    private Integer vales5 = 0;

    @NotNull(message = "Indica la cantidad de vales de 10 (puede ser 0)")
    @Min(value = 0, message = "La cantidad de vales de 10 no puede ser negativa")
    @Max(value = 99, message = "No se pueden pedir más de 99 vales de 10 por placa")
    private Integer vales10 = 0;

    @NotNull(message = "Indica la cantidad de vales de 20 (puede ser 0)")
    @Min(value = 0, message = "La cantidad de vales de 20 no puede ser negativa")
    @Max(value = 99, message = "No se pueden pedir más de 99 vales de 20 por placa")
    private Integer vales20 = 0;

    private BigDecimal total;

    /** Solo en las respuestas. */
    private String placa;
}
