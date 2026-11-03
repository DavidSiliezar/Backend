package ApiFleetManager.FleetManager.Asignacionvehiculo.DTO;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;

@Data
public class AsignacionvehiculoDTO {

    private Integer idAsignacion;

    @NotNull(message = "El usuario/motorista es obligatorio")
    private Integer fkUsuario;

    @NotNull(message = "El vehículo es obligatorio")
    private Integer fkVehiculo;

    @NotNull(message = "La fecha de asignación es obligatoria")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date fechaasignacion;



    @Size(max = 300, message = "Las observaciones no pueden superar 300 caracteres")
    private String observaciones;

    private Double presupuestoMensual;

    private String nombreUsuario;
    private String placaVehiculo;
}
