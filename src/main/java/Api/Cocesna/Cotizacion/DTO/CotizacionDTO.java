package Api.Cocesna.Cotizacion.DTO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/** Cotizacion de un taller. Los campos de solo lectura se llenan en las respuestas. */
@Data
public class CotizacionDTO {

    private Integer idCotizacion;

    @NotNull(message = "Elige el taller que cotiza")
    private Integer idTaller;

    @NotNull(message = "Indica el monto cotizado")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0")
    @DecimalMax(value = "1000000.00", message = "El monto no puede superar $1,000,000.00")
    private BigDecimal monto;

    @Size(max = 300, message = "La descripción no puede superar 300 caracteres")
    private String descripcion;

    // ---- solo lectura
    private Integer idRegistro;
    private String nombreTaller;
    private boolean elegida;
    private boolean masBarata;
    private String motivoEleccion;
    private String registradoPor;
    private Date fechaRegistro;
}
