package Api.Cocesna.Uso.DTO;

import lombok.Data;

/** Conductor de un uso. En peticiones: idUsuario, iniciales y firmaBase64. En respuestas: todo menos firmaBase64. */
@Data
public class UsoConductorDTO {

    private Integer idUsuario;
    private String nombre;

    /** Iniciales en alfabeto aeronautico (ej. "Delta Sierra"). */
    private String iniciales;

    /** Firma dibujada en la movil, como imagen PNG en base64 (con o sin prefijo "data:image/png;base64,"). Solo en peticiones. */
    private String firmaBase64;

    private String firmaSalidaUrl;
    private String firmaLlegadaUrl;
    private Boolean esPrincipal;
}
