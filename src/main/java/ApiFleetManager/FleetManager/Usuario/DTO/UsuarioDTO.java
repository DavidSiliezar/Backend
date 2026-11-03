package ApiFleetManager.FleetManager.Usuario.DTO;

import ApiFleetManager.FleetManager.Security.PasswordValidator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;

@Data
public class UsuarioDTO {

    private Integer idUsuario;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 50, message = "El nombre no puede superar 50 caracteres")
    private String nombre;

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 50, message = "El apellido no puede superar 50 caracteres")
    private String apellido;

    @NotBlank(message = "El carnet es obligatorio")
    @Size(max = 15, message = "El carnet no puede superar 15 caracteres")
    private String carnet;

    @NotBlank(message = "El DUI es obligatorio")
    @Pattern(regexp = "^[0-9]{8}-[0-9]{1}$", message = "El DUI debe tener el formato 00000000-0")
    private String dui;

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = "^[267][0-9]{3}-[0-9]{4}$", message = "El teléfono debe tener el formato 0000-0000 y comenzar con 7, 6 o 2")
    private String telefono;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo debe tener un formato válido")
    @Size(max = 50, message = "El correo no puede superar 50 caracteres")
    private String correo;

    @NotBlank(message = "La contraseña es obligatoria")
    @Pattern(regexp = "^(\\$argon2.*|(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^a-zA-Z0-9\\sáéíóúÁÉÍÓÚñÑüÜ])\\S{8,})$",
            message = PasswordValidator.PASSWORD_MESSAGE)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String passwordhash;

    @NotNull(message = "El rol es obligatorio")
    private Integer fkRol;

    // Campo enriquecido de solo lectura
    private String nombreRol;
    
    private String imagen;
    private String imagenPublicId;
}
