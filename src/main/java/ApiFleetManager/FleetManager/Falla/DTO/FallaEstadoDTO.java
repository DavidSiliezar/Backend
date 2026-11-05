package ApiFleetManager.FleetManager.Falla.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FallaEstadoDTO {

    @NotBlank(message = "El estado es obligatorio")
    private String estado;

    @Size(max = 1000, message = "La nota no puede superar 1000 caracteres")
    private String notaResolucion;
}
