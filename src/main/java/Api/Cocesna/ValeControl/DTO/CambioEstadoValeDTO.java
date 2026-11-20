package Api.Cocesna.ValeControl.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** Cambio de estado de un vale (o de varios si viene "ids"): ASIGNADO, USADO, ANULADO o DISPONIBLE. */
@Data
public class CambioEstadoValeDTO {

    @NotBlank(message = "El estado es obligatorio")
    private String estado;

    /** Solo para el cambio en lote (POST /lote). */
    private List<Integer> ids;

    private Integer idVehiculo;
    private Integer idSitio;
    private Integer idFactura;
    private LocalDate fecha;

    @Size(max = 300, message = "Las observaciones no pueden superar 300 caracteres")
    private String observaciones;
}
