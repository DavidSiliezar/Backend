package ApiFleetManager.FleetManager.Authentication.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class FirstUserSendCodeDTO {
    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @NotBlank(message = "El apellido es obligatorio")
    private String apellido;

    @NotBlank(message = "El DUI es obligatorio")
    private String dui;

    @NotBlank(message = "El telefono es obligatorio")
    @Pattern(regexp = "^[267][0-9]{3}-[0-9]{4}$", message = "El teléfono debe tener el formato 0000-0000 y comenzar con 7, 6 o 2")
    private String telefono;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El formato de correo no es valido")
    private String correo;
}
