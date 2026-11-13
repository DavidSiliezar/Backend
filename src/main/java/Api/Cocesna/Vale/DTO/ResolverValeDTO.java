package Api.Cocesna.Vale.DTO;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** Aprobar: firma (obligatoria) y, si se desea, otra persona que reciba los vales. Rechazar: la respuesta. */
@Data
public class ResolverValeDTO {

    /** Firma de quien aprueba, como imagen en base64 (data URL o solo el contenido). */
    private String firmaBase64;

    /** Usuario que recibe los vales; vacio = quien los solicito. */
    private Integer idUsuarioEntrega;

    @Size(max = 500, message = "La respuesta no puede superar 500 caracteres")
    private String respuesta;
}
