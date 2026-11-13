package Api.Cocesna.Usuario;

import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Reglas de permisos entre administradores (E5): se validan en el servidor. */
class PermisosTrabajadoresTest {

    private static final String ADMIN = "Administrador";
    private static final String TECNICO = "Técnico de Mantenimiento";

    private UsuarioRepository repo;
    private PermisosTrabajadores permisos;

    private UsuarioEntity superadmin;   // id 1: acceso total
    private UsuarioEntity lector;       // id 2: admin restringido con Trabajadores en solo lectura
    private UsuarioEntity editor;       // id 3: admin restringido con Trabajadores editable
    private UsuarioEntity tecnico;      // id 4

    @BeforeEach
    void preparar() {
        repo = mock(UsuarioRepository.class);
        permisos = new PermisosTrabajadores(repo);
        superadmin = usuario(1, "super@x.com", ADMIN, 1, null);
        lector = usuario(2, "lector@x.com", ADMIN, 2, "inicio,trabajadores,vehiculos");
        editor = usuario(3, "editor@x.com", ADMIN, 2, "inicio,trabajadores,trabajadores_editar");
        tecnico = usuario(4, "tec@x.com", TECNICO, 3, null);
        for (UsuarioEntity u : List.of(superadmin, lector, editor, tecnico)) {
            when(repo.findByCorreoIgnoreCase(u.getCorreo())).thenReturn(Optional.of(u));
            when(repo.findById(u.getIdUsuario())).thenReturn(Optional.of(u));
        }
        // por defecto hay dos administradores con acceso total
        when(repo.countByRol_NombrerolIgnoreCaseAndActivoAndInterfacesIsNull(ADMIN, 1)).thenReturn(2L);
    }

    private static UsuarioEntity usuario(int id, String correo, String rol, int idRol, String interfaces) {
        RolEntity r = new RolEntity();
        r.setIdRol(idRol);
        r.setNombrerol(rol);
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setCorreo(correo);
        u.setRol(r);
        u.setInterfaces(interfaces);
        u.setActivo(1);
        return u;
    }

    private static UsernamePasswordAuthenticationToken auth(String correo) {
        return new UsernamePasswordAuthenticationToken(correo, null);
    }

    @Test
    void soloQuienTieneTrabajadoresEditableAdministra() {
        assertTrue(permisos.puedeEditar(auth("super@x.com")), "acceso total");
        assertTrue(permisos.puedeEditar(auth("editor@x.com")), "Trabajadores editable");
        assertFalse(permisos.puedeEditar(auth("lector@x.com")), "Trabajadores en solo lectura");
        assertFalse(permisos.puedeEditar(auth("tec@x.com")));
        assertFalse(permisos.puedeEditar(null));
        assertFalse(permisos.puedeEditar(auth("nadie@x.com")));
        superadmin.setActivo(0);
        assertFalse(permisos.puedeEditar(auth("super@x.com")), "una cuenta desactivada no administra");
    }

    @Test
    void nadieCambiaSusPropiosPermisos() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> permisos.exigirCambioDePermisos("super@x.com", 1, List.of("inicio")));
        assertTrue(e.getMessage().contains("propios permisos"));
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirCambioDePermisos("editor@x.com", 3, null));
    }

    @Test
    void unAdminEnSoloLecturaOUnTecnicoNoCambianPermisosDeOtros() {
        assertThrows(AccessDeniedException.class, () -> permisos.exigirCambioDePermisos("lector@x.com", 4, List.of("inicio")));
        assertThrows(AccessDeniedException.class, () -> permisos.exigirCambioDePermisos("tec@x.com", 2, List.of("inicio")));
    }

    @Test
    void unAdminConAccesoTotalDecideElAccesoDeOtroAdmin() {
        assertDoesNotThrow(() -> permisos.exigirCambioDePermisos("super@x.com", 2, List.of("inicio", "vehiculos")));
        assertDoesNotThrow(() -> permisos.exigirCambioDePermisos("editor@x.com", 2, null), "darle acceso total tambien se permite");
        assertDoesNotThrow(() -> permisos.exigirCambioDePermisos("super@x.com", 4, List.of("inicio", "gps")));
    }

    @Test
    void siempreQuedaUnAdminConAccesoTotal() {
        // solo existe un superadmin activo (el objetivo): no se le puede quitar el acceso
        when(repo.countByRol_NombrerolIgnoreCaseAndActivoAndInterfacesIsNull(ADMIN, 1)).thenReturn(1L);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> permisos.exigirCambioDePermisos("editor@x.com", 1, List.of("inicio", "vehiculos")));
        assertTrue(e.getMessage().contains("al menos un administrador"));
        // tampoco desactivarlo ni eliminarlo
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirBaja("editor@x.com", 1, "desactivar"));
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirBaja("editor@x.com", 1, "eliminar"));
        // ni cambiarle el rol
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirEdicion("editor@x.com", 1, 3));
        // dejarlo con acceso total (sin cambio real) si se permite
        assertDoesNotThrow(() -> permisos.exigirCambioDePermisos("editor@x.com", 1, null));
    }

    @Test
    void conOtroSuperadminSiSePuedeRestringirAlPrimero() {
        assertDoesNotThrow(() -> permisos.exigirCambioDePermisos("editor@x.com", 1, List.of("inicio")));
        assertDoesNotThrow(() -> permisos.exigirBaja("editor@x.com", 1, "desactivar"));
    }

    @Test
    void nadieSeDaDeBajaASiMismo() {
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirBaja("super@x.com", 1, "desactivar"));
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirBaja("editor@x.com", 3, "eliminar"));
    }

    @Test
    void soloQuienAdministraDaDeBajaAOtros() {
        assertThrows(AccessDeniedException.class, () -> permisos.exigirBaja("lector@x.com", 4, "desactivar"));
        assertThrows(AccessDeniedException.class, () -> permisos.exigirBaja("tec@x.com", 2, "eliminar"));
        assertDoesNotThrow(() -> permisos.exigirBaja("editor@x.com", 4, "desactivar"));
    }

    @Test
    void cadaQuienEditaSusDatosPeroNoSuRolNiLosDeOtrosSinPermiso() {
        assertDoesNotThrow(() -> permisos.exigirEdicion("tec@x.com", 4), "su propio perfil");
        assertDoesNotThrow(() -> permisos.exigirEdicion("tec@x.com", 4, 3), "mismo rol: no es un cambio");
        assertThrows(IllegalArgumentException.class, () -> permisos.exigirEdicion("tec@x.com", 4, 1),
                "un tecnico no se asciende a administrador");
        assertThrows(AccessDeniedException.class, () -> permisos.exigirEdicion("tec@x.com", 2), "datos de otro");
        assertThrows(AccessDeniedException.class, () -> permisos.exigirEdicion("lector@x.com", 4), "admin en lectura");
        assertDoesNotThrow(() -> permisos.exigirEdicion("editor@x.com", 4), "admin editable");
    }

    @Test
    void sesionNulaODesactivadaSeRechaza() {
        assertThrows(AccessDeniedException.class, () -> permisos.exigirEdicion(null, 4));
        assertThrows(AccessDeniedException.class, () -> permisos.exigirEdicion("fantasma@x.com", 4));
        tecnico.setActivo(0);
        assertThrows(AccessDeniedException.class, () -> permisos.exigirEdicion("tec@x.com", 4));
    }
}
