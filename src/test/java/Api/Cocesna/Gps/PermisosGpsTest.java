package Api.Cocesna.Gps;

import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PermisosGpsTest {

    private final UsuarioRepository repo = mock(UsuarioRepository.class);
    private final PermisosGps permisos = new PermisosGps(repo);

    private Authentication como(String correo, String rol, String interfaces, Integer activo) {
        RolEntity r = new RolEntity();
        r.setNombrerol(rol);
        UsuarioEntity u = new UsuarioEntity();
        u.setCorreo(correo);
        u.setRol(r);
        u.setInterfaces(interfaces);
        u.setActivo(activo);
        when(repo.findByCorreoIgnoreCase(correo)).thenReturn(Optional.of(u));
        return new UsernamePasswordAuthenticationToken(correo, null, List.of());
    }

    @Test
    @DisplayName("El administrador entra al GPS")
    void administrador() {
        assertTrue(permisos.puede(como("admin@x.test", "Administrador", null, 1)));
        assertTrue(permisos.puede(como("admin2@x.test", "Administrador", "inicio,vehiculos", 1)));
    }

    @Test
    @DisplayName("Un técnico con el permiso gps entra; sin él, no")
    void tecnicoConYSinPermiso() {
        assertTrue(permisos.puede(como("con@x.test", "Técnico de Mantenimiento", "inicio,gps", 1)));
        assertFalse(permisos.puede(como("sin@x.test", "Técnico de Mantenimiento", "inicio,vehiculos,fallas", 1)));
    }

    @Test
    @DisplayName("Usuario desactivado, desconocido o sin sesión: no entra")
    void casosNegados() {
        assertFalse(permisos.puede(como("baja@x.test", "Administrador", null, 0)));
        when(repo.findByCorreoIgnoreCase("nadie@x.test")).thenReturn(Optional.empty());
        assertFalse(permisos.puede(new UsernamePasswordAuthenticationToken("nadie@x.test", null, List.of())));
        assertFalse(permisos.puede(null));
    }

    @Test
    @DisplayName("Todo /api/gps/** exige el permiso (anotación en el controlador)")
    void controladorProtegido() {
        PreAuthorize regla = GpsController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(regla);
        assertEquals("@permisosGps.puede(authentication)", regla.value());
    }
}
