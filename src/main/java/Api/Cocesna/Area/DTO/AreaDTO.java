package Api.Cocesna.Area.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AreaDTO {

    private Integer idArea;

    @NotBlank(message = "El nombre del area es obligatorio")
    @Size(max = 80, message = "El nombre no puede superar 80 caracteres")
    private String nombre;

    @Size(max = 20, message = "Las siglas no pueden superar 20 caracteres")
    private String siglas;

    @Size(max = 120, message = "El encargado no puede superar 120 caracteres")
    private String encargado;

    /** true = aparece al elegir area. */
    private Boolean activo;

    /** Solo lectura: cuantos vehiculos tiene asignados. */
    private Long totalVehiculos;
}
