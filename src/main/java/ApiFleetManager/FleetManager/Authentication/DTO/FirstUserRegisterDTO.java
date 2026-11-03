package ApiFleetManager.FleetManager.Authentication.DTO;

import ApiFleetManager.FleetManager.Security.PasswordValidator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class FirstUserRegisterDTO {
    private String nombre;
    private String apellido;
    private String dui;
    private String telefono;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El formato de correo no es valido")
    private String correo;

    @NotBlank(message = "El codigo es obligatorio")
    private String codigo;

    @NotBlank(message = "La contrasena es obligatoria")
    @Pattern(regexp = PasswordValidator.PASSWORD_REGEX, message = PasswordValidator.PASSWORD_MESSAGE)
    private String password;
}
