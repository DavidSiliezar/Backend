package ApiFleetManager.FleetManager.Gasolinera.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;

@Data
public class GasolineraDTO {

    private Integer idGasolinera;

    @NotBlank(message = "El nombre de la gasolinera es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    private String nombre;

    @Size(max = 250, message = "La dirección no puede superar 250 caracteres")
    private String direccion;

    @Pattern(regexp = "^(SV|GT|BZ|HN|NI|CR)?$", message = "El país debe ser SV, GT, BZ, HN, NI o CR")
    private String pais;

    @Size(max = 20, message = "El teléfono no puede superar 20 caracteres")
    @Pattern(regexp = "^[0-9+() -]*$", message = "El teléfono solo admite números, espacios, +, - y paréntesis")
    private String telefono;

    private Boolean activa;

    // Solo lectura
    private Date fechaCreacion;
    private String creadaPor;
    /** Cantidad de cargas de combustible registradas en esta gasolinera. */
    private Long totalCargas;
}
