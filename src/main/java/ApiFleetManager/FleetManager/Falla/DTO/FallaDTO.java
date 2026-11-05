package ApiFleetManager.FleetManager.Falla.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FallaDTO {

    private Integer idFalla;

    @NotNull(message = "El vehículo es obligatorio")
    private Integer fkVehiculo;

    @NotBlank(message = "La categoría es obligatoria")
    @Size(max = 30, message = "La categoría no puede superar 30 caracteres")
    private String categoria;

    @NotBlank(message = "La gravedad es obligatoria")
    @Size(max = 20, message = "La gravedad no puede superar 20 caracteres")
    private String gravedad;

    @NotBlank(message = "La descripción de la falla es obligatoria")
    @Size(max = 1000, message = "La descripción no puede superar 1000 caracteres")
    private String descripcion;

    @DecimalMin(value = "0", message = "El kilometraje no puede ser negativo")
    private Double kilometraje;

    // Campos de solo lectura (los llena el servidor)
    private String imagen;
    private String estado;
    private String notaResolucion;
    private LocalDateTime fechaReporte;
    private LocalDateTime fechaActualizacion;
    private Integer fkUsuario;
    private String nombreConductor;
    private String placaVehiculo;
    private String descripcionVehiculo;
    private Integer fkResponsable;
    private String nombreResponsable;
}
