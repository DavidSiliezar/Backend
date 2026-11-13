package Api.Cocesna.Vale.DTO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** Cuerpo de la solicitud: las placas con sus vales y, opcionalmente, el total esperado y un motivo. */
@Data
public class SolicitudValeDTO {

    @NotEmpty(message = "Agrega al menos una placa con sus vales")
    @Valid
    private List<ValeLineaDTO> lineas;

    @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
    private String motivo;

    /** Total general que la pantalla le mostro al usuario; si viene, debe coincidir con la suma de las lineas. */
    private BigDecimal total;
}
