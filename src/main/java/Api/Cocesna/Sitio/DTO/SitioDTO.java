package Api.Cocesna.Sitio.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SitioDTO {

    private Integer idSitio;

    @NotBlank(message = "El nombre del sitio es obligatorio")
    @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
    private String nombre;

    /** true = aparece al elegir destino. */
    private Boolean activo;
}
