package Api.Cocesna.Factura.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

@Data
public class FacturaCombustibleDTO {

    private Integer idFactura;

    @NotBlank(message = "El numero de factura es obligatorio")
    @Size(max = 30, message = "El numero de factura no puede superar 30 caracteres")
    private String numeroFactura;

    @NotNull(message = "La fecha de emision es obligatoria")
    private LocalDate fechaEmision;

    @NotNull(message = "Elige la placa del vehiculo")
    private Integer idVehiculo;

    /** Solo lectura. */
    private String placa;

    @Size(max = 30, message = "El tipo de combustible no puede superar 30 caracteres")
    private String tipoCombustible;

    @NotNull(message = "Los galones son obligatorios")
    @DecimalMin(value = "0.0001", message = "Los galones deben ser mayores a 0")
    private BigDecimal galones;

    /** Precio por galon sin impuestos. */
    @NotNull(message = "El precio por galon es obligatorio")
    @DecimalMin(value = "0.0001", message = "El precio por galon debe ser mayor a 0")
    private BigDecimal precioGalon;

    /** Total de Fovial de la factura. */
    @NotNull(message = "El Fovial es obligatorio (0 si no aplica)")
    @DecimalMin(value = "0", message = "El Fovial no puede ser negativo")
    private BigDecimal fovial;

    /** Total de Cotrans (AD-Valorem) de la factura. */
    @NotNull(message = "El Cotrans es obligatorio (0 si no aplica)")
    @DecimalMin(value = "0", message = "El Cotrans no puede ser negativo")
    private BigDecimal cotrans;

    @NotNull(message = "El total pagado es obligatorio")
    @DecimalMin(value = "0.01", message = "El total debe ser mayor a 0")
    private BigDecimal total;

    @Size(max = 300, message = "Los cupones no pueden superar 300 caracteres")
    private String cupones;

    // ---- solo lectura
    private String registradaPor;
    private Date fechaRegistro;

    /** Suma de las cargas por vale de esa placa (mismo dia o +-1 dia, sin rechazadas). */
    private BigDecimal sumaCargas;
    /** total de la factura menos sumaCargas. */
    private BigDecimal diferenciaCargas;
    /** true si las cargas suman el total de la factura (tolerancia de 1 centavo). */
    private Boolean coincideConCargas;
}
