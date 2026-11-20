package Api.Cocesna.Factura.DTO;

import lombok.Data;

import java.time.LocalDate;

/** Ultimo kilometraje final registrado en una factura de un vehiculo; sirve para sugerir el km inicial de la siguiente. */
@Data
public class UltimoKmDTO {
    private Double kmFinal;
    private String numeroFactura;
    private LocalDate fechaEmision;
}
