package Api.Cocesna.Factura.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

@Data
public class FacturaCombustibleDTO {

    private Integer idFactura;

    @NotBlank(message = "El numero de factura es obligatorio")
    @Size(max = 50, message = "El numero de factura no puede superar 50 caracteres")
    private String numeroFactura;

    @NotNull(message = "La fecha de emision es obligatoria")
    private LocalDate fechaEmision;

    /** Placa del vehiculo. Una factura lleva placa O sitio (planta), nunca ambos ni ninguno. */
    private Integer idVehiculo;

    /** Solo lectura. */
    private String placa;

    /** Sitio (planta de emergencia) cuando la factura no es de un vehiculo. */
    private Integer idSitio;

    /** Solo lectura. */
    private String nombreSitio;

    /** Kilometraje del tablero al iniciar el llenado. Obligatorio si se escribe kmFinal. */
    @DecimalMin(value = "0", message = "El km inicial no puede ser negativo")
    private Double kmInicial;

    /**
     * Kilometraje del tablero al terminar el llenado; no puede ser menor que kmInicial. Opcional: al registrar la factura siguiente
     * del mismo vehiculo se completa con el km inicial de esa nueva (sin pisar uno escrito a mano).
     */
    @DecimalMin(value = "0", message = "El km final no puede ser negativo")
    private Double kmFinal;

    /** Solo lectura: true si el km final lo completo el sistema (se actualiza solo al corregir el km inicial de la factura siguiente). */
    private Boolean kmFinalAuto;

    /** Solo lectura: km inicial de la factura siguiente de la placa, cuando el km final escrito a mano no coincide con el. */
    private Double kmSiguiente;

    /** Solo lectura: kmFinal - kmInicial. */
    private Double kmRecorridos;

    /** Mes en que se liquida, "yyyy-MM". Opcional: si no viene, es el mes de emision. */
    @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "El mes de liquidacion debe tener el formato aaaa-mm")
    private String mesLiquidacion;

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
    /** true si no hay ninguna carga registrada con la que comparar (la diferencia no significa que la factura este mal). */
    private Boolean sinCargas;
}
