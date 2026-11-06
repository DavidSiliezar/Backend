package ApiFleetManager.FleetManager.Combustible.DTO;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;

@Data
public class CombustibleDTO {

    private Integer idCombustible;

    @NotNull(message = "Los galones totales son obligatorios")
    @DecimalMin(value = "0.01", message = "Los galones deben ser mayores a 0")
    private Double galonestotales;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date fechacarga;

    @NotNull(message = "El costo es obligatorio")
    @DecimalMin(value = "0.01", message = "El costo debe ser mayor a 0")
    private Double costo;

    @NotBlank(message = "La imagen de la factura es obligatoria")
    @Size(max = 250, message = "La URL de la factura no puede superar 250 caracteres")
    private String imagenfactura;

    private String imagenfacturaPublicId;

    @NotBlank(message = "El tipo de combustible es obligatorio")
    @Pattern(regexp = "Diésel|Gasolina Regular|Gasolina Súper", message = "El tipo de combustible debe ser 'Diésel', 'Gasolina Regular' o 'Gasolina Súper'")
    private String tipocombustible;

    @NotNull(message = "El vehículo es obligatorio")
    private Integer fkVehiculo;

    @NotNull(message = "El conductor es obligatorio")
    private Integer fkUsuario;

    @Pattern(regexp = "Aprobado|Pendiente|Rechazado", message = "El estado debe ser 'Aprobado', 'Pendiente' o 'Rechazado'")
    private String estado;

    @Size(max = 300, message = "El motivo de rechazo no puede superar 300 caracteres")
    private String motivoRechazo;

    private String placaVehiculo;
    private String nombreConductor;
    private String estacion;
    /** Gasolinera del catalogo (opcional). Si viene, "estacion" se toma de su nombre. */
    private Integer fkGasolinera;
    private String marcaVehiculo;
    private String modeloVehiculo;
    private Double kilometrajeVehiculo;
}
