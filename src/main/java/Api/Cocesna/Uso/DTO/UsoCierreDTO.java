package Api.Cocesna.Uso.DTO;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** Peticion para registrar la llegada y cerrar un uso. */
@Data
public class UsoCierreDTO {

    @NotNull(message = "El kilometraje de llegada es obligatorio")
    @Min(value = 0, message = "El kilometraje no puede ser negativo")
    private Integer kmLlegada;

    /** E, 1/4, 1/2, 3/4 o F. */
    @NotBlank(message = "El nivel de combustible es obligatorio")
    private String nivelCombustible;

    @Size(max = 500, message = "Las observaciones no pueden superar 500 caracteres")
    private String observaciones;

    /** Firmas de llegada: idUsuario y firmaBase64 de cada conductor que firma. */
    private List<UsoConductorDTO> firmas;
}
