package Api.Cocesna.Factura;

import Api.Cocesna.Usuario.InterfacesWeb;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Quien ve la pantalla "Facturas y reportes": un Administrador activo con el permiso "facturas" (o con acceso total). */
@Component("permisosFacturas")
public class PermisosFacturas {

    private final UsuarioRepository usuarioRepository;

    public PermisosFacturas(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public boolean puede(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return false;
        return usuarioRepository.findByCorreoIgnoreCase(authentication.getName())
                .filter(u -> u.getActivo() == null || u.getActivo() != 0)
                .map(u -> {
                    String rol = u.getRol() != null ? u.getRol().getNombrerol() : null;
                    return InterfacesWeb.esAdministrador(rol) && InterfacesWeb.efectivas(rol, u.getInterfaces()).contains("facturas");
                })
                .orElse(false);
    }
}
