package Api.Cocesna.Gasolinera;

import Api.Cocesna.Combustible.Entity.CombustibleEntity;
import Api.Cocesna.Gasolinera.DTO.GasolineraDTO;
import Api.Cocesna.Gasolinera.Service.GasolineraService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Tipo.Entity.TipoEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(GasolineraService.class)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class GasolineraServiceTest {

    @Autowired GasolineraService service;
    @Autowired TestEntityManager em;

    private GasolineraDTO dto(String nombre, String direccion) {
        GasolineraDTO d = new GasolineraDTO();
        d.setNombre(nombre);
        d.setDireccion(direccion);
        return d;
    }

    @Test
    @DisplayName("Crear, listar, editar y eliminar (CRUD completo)")
    void crud() {
        GasolineraDTO creada = service.crear(dto("  Texaco   Centro ", "Av. Principal"), null);
        assertNotNull(creada.getIdGasolinera());
        assertEquals("Texaco Centro", creada.getNombre());
        assertTrue(creada.getActiva());
        assertEquals("SV", creada.getPais());

        assertEquals(1, service.listar(false).size());

        GasolineraDTO cambios = dto("Texaco Norte", "Calle 2");
        cambios.setActiva(false);
        GasolineraDTO editada = service.actualizar(creada.getIdGasolinera(), cambios);
        assertEquals("Texaco Norte", editada.getNombre());
        assertFalse(editada.getActiva());
        assertEquals(0, service.listar(true).size());
        assertEquals(1, service.listar(false).size());

        service.eliminar(creada.getIdGasolinera());
        assertTrue(service.listar(false).isEmpty());
    }

    @Test
    @DisplayName("No permite duplicar nombre + dirección (sin distinguir mayúsculas)")
    void duplicadas() {
        service.crear(dto("Uno", "Calle 1"), null);
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto("UNO", "calle 1"), null));
        // misma marca en otra dirección sí es otra sucursal
        assertDoesNotThrow(() -> service.crear(dto("Uno", "Calle 2"), null));
    }

    @Test
    @DisplayName("Una gasolinera con cargas no se elimina: se desactiva para conservar el historial")
    void noEliminaConCargas() {
        GasolineraDTO g = service.crear(dto("Shell", "Km 10"), null);

        RolEntity rol = new RolEntity();
        rol.setNombrerol("Conductor");
        em.persist(rol);
        UsuarioEntity u = new UsuarioEntity();
        u.setNombre("A"); u.setApellido("B"); u.setCarnet("C1"); u.setDui("00000000-0");
        u.setTelefono("7000-0000"); u.setCorreo("a@b.com"); u.setPasswordhash("x"); u.setRol(rol);
        em.persist(u);

        CombustibleEntity c = new CombustibleEntity();
        c.setGalonestotales(5.0); c.setCosto(20.0); c.setImagenfactura("http://x/f.jpg");
        c.setTipocombustible("Diésel"); c.setFechacarga(new java.util.Date());
        c.setUsuario(u);
        c.setGasolinera(em.find(Api.Cocesna.Gasolinera.Entity.GasolineraEntity.class, g.getIdGasolinera()));
        // el vehiculo es obligatorio en la tabla: se crea el minimo necesario
        em.persist(c.getGasolinera());
        c.setVehiculo(vehiculoMinimo());
        em.persist(c);
        em.flush();

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.eliminar(g.getIdGasolinera()));
        assertTrue(e.getMessage().contains("Desactívala"));
        assertEquals(1L, service.listar(false).get(0).getTotalCargas());
    }

    private VehiculoEntity vehiculoMinimo() {
        Api.Cocesna.Marca.Entity.MarcaEntity marca = new Api.Cocesna.Marca.Entity.MarcaEntity();
        marca.setNombremarca("M");
        em.persist(marca);
        Api.Cocesna.Modelo.Entity.ModeloEntity modelo = new Api.Cocesna.Modelo.Entity.ModeloEntity();
        modelo.setNombremodelo("Mo");
        modelo.setMarca(marca);
        em.persist(modelo);
        TipoEntity tipo = new TipoEntity();
        tipo.setNombretipo("T");
        tipo.setModelo(modelo);
        em.persist(tipo);
        VehiculoEntity v = new VehiculoEntity();
        v.setPlaca("P-1"); v.setNumerovin("VIN1"); v.setAnio(2020); v.setEstado("Activo");
        v.setKilometraje(10.0); v.setTipo(tipo);
        em.persist(v);
        return v;
    }

    @Test
    @DisplayName("La dirección es obligatoria al crear y al editar")
    void direccionObligatoria() {
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto("Puma", null), null));
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto("Puma", "   "), null));
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto("Puma", "Ab"), null));
        GasolineraDTO g = service.crear(dto("Puma", "Km 12 carretera"), null);
        assertThrows(IllegalArgumentException.class, () -> service.actualizar(g.getIdGasolinera(), dto("Puma", "")));
    }

    @Test
    @DisplayName("Detecta duplicados aunque cambien tildes, espacios o signos")
    void duplicadasNormalizadas() {
        service.crear(dto("Gasolinera Ceibo", "Colonia Escalón, Calle 3"), null);
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto("gasolinera  ceibo", "colonia escalon calle 3"), null));
    }

    @Test
    @DisplayName("Una gasolinera antigua sin dirección se puede desactivar sin pedirle dirección")
    void antiguaSinDireccionSePuedeDesactivar() {
        Api.Cocesna.Gasolinera.Entity.GasolineraEntity vieja = new Api.Cocesna.Gasolinera.Entity.GasolineraEntity();
        vieja.setNombre("Texaco");
        vieja.setPais("SV");
        vieja.setActiva(1);
        vieja.setFechaCreacion(new java.util.Date());
        em.persistAndFlush(vieja);
        GasolineraDTO cambios = dto("Texaco", null);
        cambios.setActiva(false);
        GasolineraDTO resultado = assertDoesNotThrow(() -> service.actualizar(vieja.getIdGasolinera(), cambios));
        assertFalse(resultado.getActiva());
    }
}
