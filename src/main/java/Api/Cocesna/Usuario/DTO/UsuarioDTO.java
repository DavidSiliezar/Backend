package Api.Cocesna.Usuario.DTO;

import Api.Cocesna.Security.PasswordValidator;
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

    /** Iniciales en alfabeto aeronautico (ej. Foxtrot Romeo). Si viene vacio, se generan del nombre. */
    @Size(max = 40, message = "Las iniciales no pueden superar 40 caracteres")
    private String carnet;

    @NotBlank(message = "El documento de identidad es obligatorio")
    @Size(max = 20, message = "El documento de identidad no puede superar 20 caracteres")
    private String dui;

    @NotBlank(message = "El teléfono es obligatorio")
    @Size(max = 9, message = "El teléfono no puede superar 9 caracteres")
    private String telefono;

    @Pattern(regexp = "^(SV|GT|BZ|HN|NI|CR)?$", message = "El país debe ser SV, GT, BZ, HN, NI o CR")
    private String pais;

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

    /** "ADMINISTRATIVO" o "TECNICO" (vacio = sin definir). Se acepta tambien "Técnico", "administrativo", etc. */
    private String tipoPersonal;
    
    private String imagen;
    private String imagenPublicId;

    // Estado de la cuenta (solo lectura; se cambia con PATCH /usuarios/{id}/estado)
    private Boolean activo;
    private java.util.Date fechaBaja;
    private String motivoBaja;

    /**
     * Pantallas web habilitadas. En el alta solo se respeta si el rol no es Administrador;
     * en las lecturas devuelve las efectivas del usuario.
     */
    private java.util.List<String> interfaces;
}
