package Api.Cocesna.Accidente;

import Api.Cocesna.Accidente.Entity.AccidenteEntity;
import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Marca.Entity.MarcaEntity;
import Api.Cocesna.Modelo.Entity.ModeloEntity;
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

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** /api/accidentes/propios: el técnico recibe solo sus incidentes, del más reciente al más antiguo. */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:accidentes_propios;MODE=Oracle;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AccidentePropiosRepositoryTest {

    @Autowired
    private AccidenteRepository repo;
    @Autowired
    private TestEntityManager tem;

    private int poliza = 0;

    @Test
    @DisplayName("Solo devuelve los incidentes del correo pedido, sin importar mayúsculas")
    void soloLosPropios() {
        RolEntity rol = new RolEntity();
        rol.setNombrerol("Técnico de Mantenimiento");
        tem.persist(rol);
        UsuarioEntity ana = usuario("ana@test.com", "1", rol);
        UsuarioEntity beto = usuario("beto@test.com", "2", rol);

        MarcaEntity marca = new MarcaEntity();
        marca.setNombremarca("Toyota");
        tem.persist(marca);
        ModeloEntity modelo = new ModeloEntity();
        modelo.setNombremodelo("Hilux");
        modelo.setMarca(marca);
        tem.persist(modelo);
        TipoEntity tipo = new TipoEntity();
        tipo.setNombretipo("Pickup");
        tipo.setModelo(modelo);
        tem.persist(tipo);
        VehiculoEntity v = new VehiculoEntity();
        v.setPlaca("P001");
        v.setAnio(2020);
        v.setKilometraje(1000.0);
        v.setNumerovin("VIN00000000000001");
        v.setEstado("Operativo");
        v.setTipo(tipo);
        tem.persist(v);

        accidente(ana, v, "Viejo", LocalDateTime.of(2026, 10, 1, 8, 0));
        accidente(beto, v, "De otro", LocalDateTime.of(2026, 11, 5, 8, 0));
        accidente(ana, v, "Reciente", LocalDateTime.of(2026, 11, 20, 8, 0));
        tem.flush();
        tem.clear();

        List<AccidenteEntity> propios = repo.findPropios("ANA@test.com");
        assertEquals(List.of("Reciente", "Viejo"), propios.stream().map(AccidenteEntity::getLugar).toList());
        assertEquals("P001", propios.get(0).getVehiculo().getPlaca());
        assertTrue(repo.findPropios("nadie@test.com").isEmpty());
    }

    private UsuarioEntity usuario(String correo, String n, RolEntity rol) {
        UsuarioEntity u = new UsuarioEntity();
        u.setNombre("N" + n);
        u.setApellido("A" + n);
        u.setCarnet("C" + n);
        u.setDui("0000000" + n + "-0");
        u.setTelefono("7000-000" + n);
        u.setCorreo(correo);
        u.setPasswordhash("hash");
        u.setRol(rol);
        return tem.persist(u);
    }

    private void accidente(UsuarioEntity u, VehiculoEntity v, String lugar, LocalDateTime fecha) {
        AccidenteEntity a = new AccidenteEntity();
        a.setUsuario(u);
        a.setVehiculo(v);
        a.setLugar(lugar);
        a.setFechaaccidente(Timestamp.valueOf(fecha));
        a.setGravedad("Leve");
        a.setAseguradora("Aseguradora");
        a.setPoliza("POL-" + (++poliza));
        a.setEstado("En Proceso");
        tem.persist(a);
    }
}
