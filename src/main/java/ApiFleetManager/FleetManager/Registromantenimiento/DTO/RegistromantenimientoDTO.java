package ApiFleetManager.FleetManager.Registromantenimiento.DTO;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;

@Data
public class RegistromantenimientoDTO {

    private Integer idRegistromantenimiento;

    @NotNull(message = "La fecha de entrada es obligatoria")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date fechaentrada;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date fechasalida;

    @Size(max = 500, message = "Las observaciones no pueden superar 500 caracteres")
    private String observaciones;

    @NotNull(message = "El vehículo es obligatorio")
    private Integer fkVehiculo;

    @NotNull(message = "El taller es obligatorio")
    private Integer fkTaller;

    @NotNull(message = "El tipo de mantenimiento es obligatorio")
    private Integer fkTipomantenimiento;

    @NotNull(message = "El estado del mantenimiento es obligatorio")
    private Integer fkEstadoMantenimiento;

    @NotNull(message = "La prioridad es obligatoria")
    private Integer fkPrioridad;

    private Integer fkAccidente;

    // Campos enriquecidos de solo lectura
    private String nombreEstado;
    private String nombrePrioridad;
    private String placaVehiculo;
    private String nombreTaller;
    private String nombreTipoMantenimiento;
    private Integer fkResponsable;
    private String nombreResponsable;
    
    private String imagen;
    private String imagenPublicId;
}
