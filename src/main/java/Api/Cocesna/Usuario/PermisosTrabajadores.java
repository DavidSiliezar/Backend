package Api.Cocesna.Usuario;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Reglas de quien puede administrar usuarios y permisos. Se validan siempre en el servidor, no solo en los botones:
 * <ol>
 *   <li>Solo un administrador con "Trabajadores" editable (o con acceso total) crea, edita, desactiva o elimina a otros
 *       y cambia sus permisos. Cualquiera puede editar sus propios datos personales.</li>
 *   <li>Nadie cambia sus propios permisos, ni su propio rol.</li>
 *   <li>Siempre queda al menos un administrador activo con acceso total: no se le puede quitar el acceso, cambiar el
 *       rol, desactivar ni eliminar al ultimo.</li>
 * </ol>
 */
@Component("permisosTrabajadores")
public class PermisosTrabajadores {

    private final UsuarioRepository repo;

    public PermisosTrabajadores(UsuarioRepository repo) {
        this.repo = repo;
    }

    /** Para {@code @PreAuthorize}: el usuario autenticado puede administrar trabajadores. */
    public boolean puedeEditar(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return false;
        return repo.findByCorreoIgnoreCase(authentication.getName())
                .filter(PermisosTrabajadores::activo)
                .map(PermisosTrabajadores::puedeAdministrar)
                .orElse(false);
    }

    /** Editar datos de {@code idObjetivo}: uno mismo (sin tocar el rol) o un administrador con permiso. */
    public void exigirEdicion(String correoActor, Integer idObjetivo, Integer nuevoRolId) {
        UsuarioEntity actor = actor(correoActor);
        UsuarioEntity objetivo = objetivo(idObjetivo);
        boolean mismo = actor.getIdUsuario().equals(objetivo.getIdUsuario());
        boolean cambiaRol = nuevoRolId != null && objetivo.getRol() != null && !nuevoRolId.equals(objetivo.getRol().getIdRol());
        if (mismo) {
            if (cambiaRol) throw new IllegalArgumentException("No puedes cambiar tu propio rol.");
            return;
        }
        if (!puedeAdministrar(actor)) {
            throw new AccessDeniedException("No tienes permiso para modificar a otros usuarios.");
        }
        if (cambiaRol) exigirOtroAdminTotal(objetivo, "cambiarle el rol");
    }

    /** Fotos, contrasenas y datos personales de otro usuario solo los toca quien administra trabajadores. */
    public void exigirEdicion(String correoActor, Integer idObjetivo) {
        exigirEdicion(correoActor, idObjetivo, null);
    }

    /** Cambiar las interfaces (permisos) de {@code idObjetivo}. */
    public void exigirCambioDePermisos(String correoActor, Integer idObjetivo, List<String> nuevas) {
        UsuarioEntity actor = actor(correoActor);
        UsuarioEntity objetivo = objetivo(idObjetivo);
        if (actor.getIdUsuario().equals(objetivo.getIdUsuario())) {
            throw new IllegalArgumentException("No puedes cambiar tus propios permisos. Pídeselo a otro administrador.");
        }
        if (!puedeAdministrar(actor)) {
            throw new AccessDeniedException("No tienes permiso para cambiar los permisos de otros usuarios.");
        }
        boolean eraTotal = esAdminTotal(objetivo);
        boolean quedaraTotal = esRolAdmin(objetivo) && InterfacesWeb.validarAdministrador(nuevas) == null;
        if (eraTotal && !quedaraTotal) exigirOtroAdminTotal(objetivo, "quitarle el acceso total");
    }

    /** Desactivar o eliminar a {@code idObjetivo}. */
    public void exigirBaja(String correoActor, Integer idObjetivo, String accion) {
        UsuarioEntity actor = actor(correoActor);
        UsuarioEntity objetivo = objetivo(idObjetivo);
        if (actor.getIdUsuario().equals(objetivo.getIdUsuario())) {
            throw new IllegalArgumentException("No puedes " + accion + " tu propia cuenta.");
        }
        if (!puedeAdministrar(actor)) {
            throw new AccessDeniedException("No tienes permiso para " + accion + " a otros usuarios.");
        }
        if (esAdminTotal(objetivo)) exigirOtroAdminTotal(objetivo, accion + "lo");
    }

    // ------------------------------------------------------------------ internos

    /** Debe existir otro administrador activo con acceso total aparte de {@code objetivo}. */
    private void exigirOtroAdminTotal(UsuarioEntity objetivo, String accion) {
        long total = repo.countByRol_NombrerolIgnoreCaseAndActivoAndInterfacesIsNull("Administrador", 1);
        boolean objetivoCuenta = esAdminTotal(objetivo) && activo(objetivo);
        long otros = total - (objetivoCuenta ? 1 : 0);
        if (otros < 1) {
            throw new IllegalArgumentException("Debe quedar al menos un administrador activo con acceso total: no se puede "
                    + accion + " al único que hay.");
        }
    }

    static boolean puedeAdministrar(UsuarioEntity u) {
        return InterfacesWeb.puedeEditarTrabajadores(nombreRol(u), u.getInterfaces());
    }

    static boolean esRolAdmin(UsuarioEntity u) {
        return InterfacesWeb.esAdministrador(nombreRol(u));
    }

    static boolean esAdminTotal(UsuarioEntity u) {
        return InterfacesWeb.esAccesoTotal(nombreRol(u), u.getInterfaces());
    }

    private static boolean activo(UsuarioEntity u) {
        return u.getActivo() == null || u.getActivo() != 0;
    }

    private static String nombreRol(UsuarioEntity u) {
        return u.getRol() == null ? null : u.getRol().getNombrerol();
    }

    private UsuarioEntity actor(String correo) {
        if (correo == null) throw new AccessDeniedException("Sesión no válida.");
        UsuarioEntity u = repo.findByCorreoIgnoreCase(correo).orElseThrow(() -> new AccessDeniedException("Sesión no válida."));
        if (!activo(u)) throw new AccessDeniedException("Tu cuenta está desactivada.");
        return u;
    }

    private UsuarioEntity objetivo(Integer id) {
        return repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));
    }
}
