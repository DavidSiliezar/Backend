package Api.Cocesna.Aseguradora.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AseguradoraDTO {

    private Integer idAseguradora;

    @NotBlank(message = "El nombre de la aseguradora es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    private String nombre;

    @NotBlank(message = "El responsable es obligatorio")
    @Size(max = 100, message = "El responsable no puede superar 100 caracteres")
    private String responsable;

    @NotBlank(message = "El teléfono del responsable es obligatorio")
    @Pattern(regexp = "^[0-9]{4}-[0-9]{4}$", message = "El teléfono debe tener el formato 0000-0000")
    private String telefono;
}
