package ApiFleetManager.FleetManager.Credito.DTO;

import lombok.Data;

import java.math.BigDecimal;

/** Credito del mes actual de un vehiculo (ambos tipos), para mostrarlo en el listado de vehiculos. */
@Data
public class CreditoVigenteDTO {
    private Integer idVehiculo;
    private BigDecimal mantenimiento;
    private String origenMantenimiento;
    private BigDecimal combustible;
    private String origenCombustible;
    /** Gasto real del mes actual de cada tipo. */
    private BigDecimal gastoMantenimiento;
    private BigDecimal gastoCombustible;
}
