package Api.Cocesna.Factura.DTO;

import lombok.Data;

import java.time.LocalDate;

/** Ultima factura de un vehiculo con kilometraje: su km inicial y, si ya se completo, el final (sirve para sugerir el km inicial de la siguiente). */
@Data
public class UltimoKmDTO {
    private Double kmInicial;
    /** Null mientras no se registre la factura siguiente (que lo completa con su km inicial). */
    private Double kmFinal;
    private String numeroFactura;
    private LocalDate fechaEmision;
}
