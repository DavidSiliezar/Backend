package Api.Cocesna.Usuario;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Rol.Repository.RolRepository;
import Api.Cocesna.Usuario.DTO.UsuarioDTO;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Usuario.Service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioEstadoInterfacesTest {

    @Mock private UsuarioRepository repo;
    @Mock private RolRepository rolRepo;
    @Mock private CloudinaryService cloudinaryService;

    private UsuarioService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(repo, rolRepo, Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8(), cloudinaryService);
    }

    private UsuarioEntity usuario(int id, String correo, String rol) {
        RolEntity r = new RolEntity();
        r.setIdRol(rol.equals("Administrador") ? 1 : 2);
        r.setNombrerol(rol);
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setCorreo(correo);
        u.setNombre("N");
        u.setApellido("A");
        u.setRol(r);
        return u;
    }

    // ------------------------------------------------------------------ desactivar cuentas

    @Test
    @DisplayName("Desactivar conserva el registro (no se borra) y guarda fecha y motivo de baja")
    void desactivaSinBorrar() {
        UsuarioEntity u = usuario(5, "tec@x.com", "Técnico de Mantenimiento");
        when(repo.findById(5)).thenReturn(Optional.of(u));
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDTO dto = service.cambiarEstado(5, false, "  Renuncia  ", "admin@x.com");

        assertFalse(dto.getActivo());
        assertEquals(0, u.getActivo());
        assertEquals("Renuncia", u.getMotivoBaja());
        assertNotNull(u.getFechaBaja());
        verify(repo, never()).deleteById(any());
        verify(repo, never()).delete(any());
    }

    @Test
    @DisplayName("Reactivar limpia la fecha y el motivo de baja")
    void reactiva() {
        UsuarioEntity u = usuario(5, "tec@x.com", "Técnico de Mantenimiento");
        u.setActivo(0);
        u.setFechaBaja(new java.util.Date());
        u.setMotivoBaja("Renuncia");
        when(repo.findById(5)).thenReturn(Optional.of(u));
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDTO dto = service.cambiarEstado(5, true, null, "admin@x.com");

        assertTrue(dto.getActivo());
        assertEquals(1, u.getActivo());
        assertNull(u.getFechaBaja());
        assertNull(u.getMotivoBaja());
    }

    @Test
    @DisplayName("Nadie puede desactivar su propia cuenta")
    void noPropiaCuenta() {
        UsuarioEntity u = usuario(1, "admin@x.com", "Administrador");
        when(repo.findById(1)).thenReturn(Optional.of(u));
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, false, null, "ADMIN@x.com"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("No se puede desactivar al único administrador activo")
    void noUltimoAdmin() {
        UsuarioEntity u = usuario(1, "admin@x.com", "Administrador");
        when(repo.findById(1)).thenReturn(Optional.of(u));
        when(repo.countByRol_NombrerolIgnoreCaseAndActivo("Administrador", 1)).thenReturn(1L);
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, false, null, "otro@x.com"));
    }

    @Test
    @DisplayName("Un administrador sí se puede desactivar si hay otro activo")
    void adminConOtroActivo() {
        UsuarioEntity u = usuario(1, "admin@x.com", "Administrador");
        when(repo.findById(1)).thenReturn(Optional.of(u));
        when(repo.countByRol_NombrerolIgnoreCaseAndActivo("Administrador", 1)).thenReturn(2L);
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));
        assertFalse(service.cambiarEstado(1, false, "Baja", "otro@x.com").getActivo());
    }

    // ------------------------------------------------------------------ interfaces

    @Test
    @DisplayName("El técnico recibe solo las interfaces que el admin le dejó (siempre con inicio)")
    void interfacesTecnico() {
        UsuarioEntity u = usuario(5, "tec@x.com", "Técnico de Mantenimiento");
        when(repo.findById(5)).thenReturn(Optional.of(u));
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDTO dto = service.actualizarInterfaces(5, List.of("mantenimiento", "talleres"));

        assertEquals(List.of("mantenimiento", "talleres", "inicio"), dto.getInterfaces());
        assertEquals("mantenimiento,talleres,inicio", u.getInterfaces());
    }

    @Test
    @DisplayName("Rechaza interfaces desconocidas y 'trabajadores' no es delegable")
    void interfacesInvalidas() {
        UsuarioEntity u = usuario(5, "tec@x.com", "Técnico de Mantenimiento");
        when(repo.findById(5)).thenReturn(Optional.of(u));
        assertThrows(IllegalArgumentException.class, () -> service.actualizarInterfaces(5, List.of("hackeo")));
        assertThrows(IllegalArgumentException.class, () -> service.actualizarInterfaces(5, List.of("trabajadores")));
    }

    @Test
    @DisplayName("Un administrador sin lista tiene acceso total; una lista completa equivale a acceso total")
    void adminAccesoTotal() {
        UsuarioEntity u = usuario(1, "admin@x.com", "Administrador");
        when(repo.findById(1)).thenReturn(Optional.of(u));
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDTO dto = service.actualizarInterfaces(1, null);
        assertNull(u.getInterfaces());
        assertTrue(dto.getInterfaces().containsAll(InterfacesWeb.TODAS));
        assertTrue(dto.getInterfaces().contains(InterfacesWeb.TRABAJADORES_EDITAR));
        assertTrue(dto.getInterfaces().contains(InterfacesWeb.SOLICITUDES_EDITAR));

        service.actualizarInterfaces(1, dto.getInterfaces());
        assertNull(u.getInterfaces(), "todas las pantallas y los dos permisos = acceso total");
    }

    @Test
    @DisplayName("A un administrador se le puede restringir: ve solo sus pantallas, en lectura o editable")
    void adminRestringido() {
        UsuarioEntity u = usuario(1, "admin2@x.com", "Administrador");
        when(repo.findById(1)).thenReturn(Optional.of(u));
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDTO dto = service.actualizarInterfaces(1, List.of("vehiculos", "trabajadores"));

        assertEquals(List.of("vehiculos", "trabajadores", "inicio"), dto.getInterfaces());
        assertFalse(InterfacesWeb.puedeEditarTrabajadores("Administrador", u.getInterfaces()), "Trabajadores en lectura");
        assertFalse(InterfacesWeb.puedeEditarSolicitudes("Administrador", u.getInterfaces()));

        service.actualizarInterfaces(1, List.of("vehiculos", "trabajadores", "trabajadores_editar", "solicitudes_editar"));
        assertTrue(InterfacesWeb.puedeEditarTrabajadores("Administrador", u.getInterfaces()), "Trabajadores editable");
        assertFalse(InterfacesWeb.puedeEditarSolicitudes("Administrador", u.getInterfaces()), "sin Solicitudes no hay edicion de vales");
    }

    @Test
    @DisplayName("Un técnico no puede recibir pantallas ni permisos de administrador")
    void tecnicoSinPantallasDeAdmin() {
        assertThrows(IllegalArgumentException.class, () -> InterfacesWeb.validar(List.of("trabajadores")));
        assertThrows(IllegalArgumentException.class, () -> InterfacesWeb.validar(List.of("trabajadores_editar")));
        assertFalse(InterfacesWeb.efectivas("Técnico de Mantenimiento", "vehiculos,trabajadores,trabajadores_editar").contains("trabajadores"));
        assertFalse(InterfacesWeb.puedeEditarTrabajadores("Técnico de Mantenimiento", null));
    }

    @Test
    @DisplayName("Sin configuración, el técnico ve todas las delegables (comportamiento actual)")
    void interfacesPorDefecto() {
        assertEquals(InterfacesWeb.DELEGABLES, InterfacesWeb.efectivas("Técnico de Mantenimiento", null));
        assertFalse(InterfacesWeb.efectivas("Técnico de Mantenimiento", null).contains("trabajadores"));
    }
}
