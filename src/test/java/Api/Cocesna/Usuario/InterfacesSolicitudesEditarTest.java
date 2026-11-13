package Api.Cocesna.Usuario;

import Api.Cocesna.Vale.PermisosVales;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterfacesSolicitudesEditarTest {

    private static final String TECNICO = "Técnico de Mantenimiento";

    @Test
    void validarConservaElPermisoDeEdicionSoloSiSolicitudesEstaHabilitado() {
        assertEquals(List.of("solicitudes", "solicitudes_editar", "inicio"),
                InterfacesWeb.validar(List.of("solicitudes", "solicitudes_editar")));
        assertEquals(List.of("mantenimiento", "inicio"),
                InterfacesWeb.validar(List.of("mantenimiento", "solicitudes_editar")));
    }

    @Test
    void efectivasNoDaEdicionPorDefectoNiSinSolicitudes() {
        assertFalse(InterfacesWeb.efectivas(TECNICO, null).contains("solicitudes_editar"));
        assertFalse(InterfacesWeb.efectivas(TECNICO, "gps,solicitudes_editar").contains("solicitudes_editar"));
        assertTrue(InterfacesWeb.efectivas(TECNICO, "solicitudes,solicitudes_editar").contains("solicitudes_editar"));
    }

    @Test
    void soloAdministradorOTecnicoConPermisoPuedenEditar() {
        assertTrue(InterfacesWeb.puedeEditarSolicitudes("Administrador", null));
        assertFalse(InterfacesWeb.puedeEditarSolicitudes(TECNICO, null));
        assertFalse(InterfacesWeb.puedeEditarSolicitudes(TECNICO, "solicitudes"));
        assertTrue(InterfacesWeb.puedeEditarSolicitudes(TECNICO, "solicitudes,solicitudes_editar"));
    }

    @Test
    void permisosValesConsultaAlUsuarioAutenticado() {
        UsuarioRepository repo = Mockito.mock(UsuarioRepository.class);
        PermisosVales permisos = new PermisosVales(repo);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken("tec@x.com", null);

        assertFalse(permisos.puedeEditar(null));
        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.empty());
        assertFalse(permisos.puedeEditar(auth));

        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(usuario(TECNICO, "solicitudes,solicitudes_editar", 1)));
        assertTrue(permisos.puedeEditar(auth));

        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(usuario(TECNICO, "solicitudes", 1)));
        assertFalse(permisos.puedeEditar(auth));

        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(usuario(TECNICO, "solicitudes,solicitudes_editar", 0)));
        assertFalse(permisos.puedeEditar(auth));
    }

    private static UsuarioEntity usuario(String rol, String interfaces, int activo) {
        RolEntity r = new RolEntity();
        r.setNombrerol(rol);
        UsuarioEntity u = new UsuarioEntity();
        u.setRol(r);
        u.setInterfaces(interfaces);
        u.setActivo(activo);
        return u;
    }
}
