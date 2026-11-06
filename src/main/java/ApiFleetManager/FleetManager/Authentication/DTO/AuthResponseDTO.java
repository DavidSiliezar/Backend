package ApiFleetManager.FleetManager.Authentication.DTO;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDTO {
    private Integer idUsuario;
    private String nombre;
    private String apellido;
    private String carnet;
    private String correo;
    private Integer idRol;
    private String nombreRol;
    private String token;
    /** Pantallas web habilitadas para el usuario (efectivas segun su rol). */
    private java.util.List<String> interfaces;
}
