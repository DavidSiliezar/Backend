package ApiFleetManager.FleetManager.Credito.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreditoResumenMesDTO {
    private int mes;
    private String periodo;
    private BigDecimal asignado;
    private BigDecimal gastado;
}
