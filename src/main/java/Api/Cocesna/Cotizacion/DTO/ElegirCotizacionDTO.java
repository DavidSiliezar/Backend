package Api.Cocesna.Cotizacion.DTO;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** Elegir una cotizacion. El motivo es obligatorio cuando no es la mas barata. */
@Data
public class ElegirCotizacionDTO {

    @Size(max = 300, message = "El motivo no puede superar 300 caracteres")
    private String motivo;
}
