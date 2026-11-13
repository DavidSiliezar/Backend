package Api.Cocesna.Vale;

import Api.Cocesna.Usuario.InterfacesWeb;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Quien puede aprobar, rechazar y eliminar solicitudes de vales: Administrador o quien tenga "solicitudes_editar". */
@Component("permisosVales")
public class PermisosVales {

    private final UsuarioRepository usuarioRepository;

    public PermisosVales(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public boolean puedeEditar(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return false;
        return usuarioRepository.findByCorreoIgnoreCase(authentication.getName())
                .filter(u -> u.getActivo() == null || u.getActivo() != 0)
                .map(u -> InterfacesWeb.puedeEditarSolicitudes(u.getRol() != null ? u.getRol().getNombrerol() : null, u.getInterfaces()))
                .orElse(false);
    }
}
