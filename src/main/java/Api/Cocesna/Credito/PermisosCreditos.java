package Api.Cocesna.Credito;

import Api.Cocesna.Usuario.InterfacesWeb;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("permisosCreditos")
public class PermisosCreditos {

    private final UsuarioRepository usuarioRepository;

    public PermisosCreditos(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public boolean puedeEditar(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return false;
        return usuarioRepository.findByCorreoIgnoreCase(authentication.getName())
                .filter(u -> u.getActivo() == null || u.getActivo() != 0)
                .map(u -> InterfacesWeb.puedeEditarCreditos(u.getRol() != null ? u.getRol().getNombrerol() : null, u.getInterfaces()))
                .orElse(false);
    }
}
