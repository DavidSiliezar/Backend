package Api.Cocesna.Usuario;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Rol.Repository.RolRepository;
import Api.Cocesna.Usuario.DTO.UsuarioDTO;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Usuario.Service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Tipo de personal (Administrativo o Técnico) de los trabajadores. */
class TipoPersonalTest {

    private UsuarioRepository repo;
    private RolRepository rolRepo;
    private UsuarioService service;

    @BeforeEach
    void preparar() {
        repo = mock(UsuarioRepository.class);
        rolRepo = mock(RolRepository.class);
        service = new UsuarioService(repo, rolRepo, Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8(),
                mock(CloudinaryService.class), null, null, null, null);
        RolEntity rol = new RolEntity();
        rol.setIdRol(2);
        rol.setNombrerol("Tecnico");
        when(rolRepo.getReferenceById(2)).thenReturn(rol);
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));
    }

    private UsuarioDTO dto(String tipo) {
        UsuarioDTO d = new UsuarioDTO();
        d.setNombre("Ana");
        d.setApellido("Prueba");
        d.setCarnet("AP1");
        d.setDui("12345678-9");
        d.setTelefono("7777-8888");
        d.setCorreo("ana@x.com");
        d.setPasswordhash("ClaveSegura2026!");
        d.setFkRol(2);
        d.setTipoPersonal(tipo);
        return d;
    }

    @Test
    void normalizaAceptandTildesYMayusculas() {
        assertEquals("TECNICO", TipoPersonal.normalizar("Técnico"));
        assertEquals("TECNICO", TipoPersonal.normalizar(" tecnico "));
        assertEquals("ADMINISTRATIVO", TipoPersonal.normalizar("Administrativo"));
        assertNull(TipoPersonal.normalizar(null));
        assertNull(TipoPersonal.normalizar("  "));
        assertThrows(IllegalArgumentException.class, () -> TipoPersonal.normalizar("Gerente"));
        assertEquals("Técnico", TipoPersonal.etiqueta("TECNICO"));
        assertEquals("Administrativo", TipoPersonal.etiqueta("ADMINISTRATIVO"));
    }

    @Test
    void registrarGuardaElTipo() throws Exception {
        UsuarioDTO r = service.insertarDatos(dto("Técnico"), null);
        assertEquals("TECNICO", r.getTipoPersonal());
        assertNull(service.insertarDatos(dto(null), null).getTipoPersonal());   // puede quedar vacío
    }

    @Test
    void registrarConTipoInvalidoFalla() {
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(dto("Otro"), null));
    }

    @Test
    void editarCambiaConservaOQuitaElTipo() throws Exception {
        UsuarioEntity e = new UsuarioEntity();
        e.setIdUsuario(5);
        e.setPais("SV");
        e.setTipoPersonal("TECNICO");
        when(repo.findById(5)).thenReturn(Optional.of(e));
        UsuarioDTO cambio = dto("Administrativo");
        cambio.setFkRol(null);
        assertEquals("ADMINISTRATIVO", service.actualizarInfo(5, cambio, null).getTipoPersonal());
        UsuarioDTO sinCampo = dto(null);
        sinCampo.setFkRol(null);
        assertEquals("ADMINISTRATIVO", service.actualizarInfo(5, sinCampo, null).getTipoPersonal());   // no lo mandó: se conserva
        UsuarioDTO quitar = dto("");
        quitar.setFkRol(null);
        assertNull(service.actualizarInfo(5, quitar, null).getTipoPersonal());
    }

    @Test
    void edicionParcialTambienLoCambia() {
        UsuarioEntity e = new UsuarioEntity();
        e.setIdUsuario(5);
        e.setPais("SV");
        when(repo.findById(5)).thenReturn(Optional.of(e));
        assertEquals("TECNICO", service.actualizarParcial(5, Map.of("tipoPersonal", "Técnico")).getTipoPersonal());
    }

    @Test
    void inicialesAeronauticas() throws Exception {
        UsuarioDTO nuevo = dto(null);
        nuevo.setCarnet("");
        assertEquals("Alfa Papa", service.insertarDatos(nuevo, null).getCarnet());   // se generan solas

        UsuarioEntity e = new UsuarioEntity();
        e.setIdUsuario(6);
        e.setPais("SV");
        e.setNombre("Ana");
        e.setApellido("Prueba");
        e.setCarnet("Alfa Papa");
        when(repo.findById(6)).thenReturn(Optional.of(e));

        UsuarioDTO renombrar = dto(null);
        renombrar.setFkRol(null);
        renombrar.setNombre("Francisco");
        renombrar.setApellido("Romero");
        renombrar.setCarnet("Alfa Papa");   // la app manda las actuales: eran automaticas, se recalculan
        assertEquals("Foxtrot Romeo", service.actualizarInfo(6, renombrar, null).getCarnet());

        UsuarioDTO aMano = dto(null);
        aMano.setFkRol(null);
        aMano.setNombre("Francisco");
        aMano.setApellido("Romero");
        aMano.setCarnet("Pancho");          // el administrador las escribe
        assertEquals("Pancho", service.actualizarInfo(6, aMano, null).getCarnet());

        UsuarioDTO otroNombre = dto(null);
        otroNombre.setFkRol(null);
        otroNombre.setNombre("Fernando");
        otroNombre.setApellido("Ruiz");
        otroNombre.setCarnet("Pancho");     // escritas a mano: se conservan aunque cambie el nombre
        assertEquals("Pancho", service.actualizarInfo(6, otroNombre, null).getCarnet());

        UsuarioDTO vaciar = dto(null);
        vaciar.setFkRol(null);
        vaciar.setNombre("Fernando");
        vaciar.setApellido("Ruiz");
        vaciar.setCarnet("");               // las borra: vuelven a ser automaticas
        assertEquals("Foxtrot Romeo", service.actualizarInfo(6, vaciar, null).getCarnet());
    }
}
