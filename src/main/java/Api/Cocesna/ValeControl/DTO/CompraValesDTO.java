package Api.Cocesna.ValeControl.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

@Data
public class CompraValesDTO {
    private Integer idCompra;

    @NotNull(message = "La fecha de la compra es obligatoria")
    private LocalDate fechaCompra;

    /** "yyyy-Tn". Si no viene, se deduce de la fecha. */
    @Pattern(regexp = "^\\d{4}-T[1-4]$", message = "El trimestre debe tener el formato aaaa-T1 a aaaa-T4")
    private String trimestre;

    @NotNull(message = "El monto transferido es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0")
    private BigDecimal monto;

    @Size(max = 100, message = "La referencia no puede superar 100 caracteres")
    private String referencia;

    @Size(max = 300, message = "Las observaciones no pueden superar 300 caracteres")
    private String observaciones;

    // solo lectura
    private String registradaPor;
    private Date fechaRegistro;
    private Integer totalVales;
    private Integer valesDisponibles;
}
