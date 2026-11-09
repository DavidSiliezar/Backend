package Api.Cocesna.Usuario;

import Api.Cocesna.Credito.PermisosCreditos;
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

class InterfacesCreditosEditarTest {

    private static final String TECNICO = "Técnico de Mantenimiento";

    @Test
    void validarConservaElPermisoDeEdicionSoloSiCreditosEstaHabilitado() {
        assertEquals(List.of("creditos", "creditos_editar", "inicio"),
                InterfacesWeb.validar(List.of("creditos", "creditos_editar")));
        assertEquals(List.of("mantenimiento", "inicio"),
                InterfacesWeb.validar(List.of("mantenimiento", "creditos_editar")));
    }

    @Test
    void efectivasNoDaEdicionPorDefectoNiSinCreditos() {
        assertFalse(InterfacesWeb.efectivas(TECNICO, null).contains("creditos_editar"));
        assertFalse(InterfacesWeb.efectivas(TECNICO, "gps,creditos_editar").contains("creditos_editar"));
        assertTrue(InterfacesWeb.efectivas(TECNICO, "creditos,creditos_editar").contains("creditos_editar"));
    }

    @Test
    void soloAdministradorOTecnicoConPermisoPuedenEditar() {
        assertTrue(InterfacesWeb.puedeEditarCreditos("Administrador", null));
        assertFalse(InterfacesWeb.puedeEditarCreditos(TECNICO, null));
        assertFalse(InterfacesWeb.puedeEditarCreditos(TECNICO, "creditos"));
        assertTrue(InterfacesWeb.puedeEditarCreditos(TECNICO, "creditos,creditos_editar"));
        assertFalse(InterfacesWeb.puedeEditarCreditos("Conductor", "creditos,creditos_editar"));
    }

    @Test
    void permisosCreditosConsultaAlUsuarioAutenticado() {
        UsuarioRepository repo = Mockito.mock(UsuarioRepository.class);
        PermisosCreditos permisos = new PermisosCreditos(repo);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken("tec@x.com", null);

        assertFalse(permisos.puedeEditar(null));
        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.empty());
        assertFalse(permisos.puedeEditar(auth));

        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(usuario(TECNICO, "creditos,creditos_editar", 1)));
        assertTrue(permisos.puedeEditar(auth));

        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(usuario(TECNICO, "creditos", 1)));
        assertFalse(permisos.puedeEditar(auth));

        Mockito.when(repo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(usuario(TECNICO, "creditos,creditos_editar", 0)));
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
