package ApiFleetManager.FleetManager.Credito.DTO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/** Credito efectivo de un vehiculo para un tipo y un periodo, con lo gastado y lo disponible. */
@Data
public class CreditoVehiculoDTO {
    private Integer idVehiculo;
    private String placa;
    private String marca;
    private String modelo;
    private String tipoVehiculo;
    private String estadoVehiculo;
    private String conductor;

    /** Combustible | Mantenimiento */
    private String tipo;
    /** YYYY-MM */
    private String periodo;
    private BigDecimal monto;
    /** asignado = fila de ese mes; heredado = mes anterior; predeterminado = valor por tipo de vehiculo; sin_asignar */
    private String origen;
    private BigDecimal gastado;
    private BigDecimal disponible;
    private Date fechaActualizacion;
    private String actualizadoPor;
}
