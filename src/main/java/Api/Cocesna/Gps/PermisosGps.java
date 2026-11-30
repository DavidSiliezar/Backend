package Api.Cocesna.Gps;

import Api.Cocesna.Usuario.InterfacesWeb;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Quién puede usar la interfaz GPS (/api/gps/**): un usuario activo que sea Administrador
 * o que tenga el permiso "gps" en sus interfaces (el administrador lo da o lo quita en Trabajadores).
 */
@Component("permisosGps")
public class PermisosGps {

    private final UsuarioRepository usuarioRepository;

    public PermisosGps(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public boolean puede(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return false;
        return usuarioRepository.findByCorreoIgnoreCase(authentication.getName())
                .filter(u -> u.getActivo() == null || u.getActivo() != 0)
                .map(u -> {
                    String rol = u.getRol() != null ? u.getRol().getNombrerol() : null;
                    return InterfacesWeb.esAdministrador(rol) || InterfacesWeb.efectivas(rol, u.getInterfaces()).contains("gps");
                })
                .orElse(false);
    }
}
