package Api.Cocesna.Uso.DTO;

import lombok.Data;

/** Vehiculo que se puede elegir al registrar una salida (sin uso abierto y no en mantenimiento). */
@Data
public class VehiculoDisponibleDTO {

    private Integer idVehiculo;
    private String placa;
    private Double kilometraje;
    private String estado;
}
