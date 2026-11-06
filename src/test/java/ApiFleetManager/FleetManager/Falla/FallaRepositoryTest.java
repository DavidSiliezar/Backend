package ApiFleetManager.FleetManager.Falla;

import ApiFleetManager.FleetManager.Falla.Entity.FallaEntity;
import ApiFleetManager.FleetManager.Falla.Repository.FallaRepository;
import ApiFleetManager.FleetManager.Falla.Service.FallaService;
import ApiFleetManager.FleetManager.Marca.Entity.MarcaEntity;
import ApiFleetManager.FleetManager.Modelo.Entity.ModeloEntity;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Tipo.Entity.TipoEntity;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Ejecuta sobre H2 (modo Oracle) las consultas reales del repositorio de fallas: filtros por especificación,
 * orden, y el grafo de carga que trae vehículo (con marca y modelo), conductor y responsable.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fallas_repo;MODE=Oracle;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FallaRepositoryTest {

    @Autowired
    private FallaRepository repo;
    @Autowired
    private TestEntityManager tem;
    @Autowired
    private EntityManager em;

    private UsuarioEntity conductor;
    private UsuarioEntity tecnico;
    private VehiculoEntity v1;
    private VehiculoEntity v2;

    @BeforeEach
    void datos() {
        RolEntity rol = new RolEntity();
        rol.setNombrerol("Conductor");
        tem.persist(rol);
        conductor = usuario("Carlos", "Conductor", "C1", "11111111-1", "7000-0001", "c@test.com", rol);
        tecnico = usuario("Tina", "Tecnico", "C2", "22222222-2", "7000-0002", "t@test.com", rol);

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
        v1 = vehiculo("P001", "VIN00000000000001", tipo);
        v2 = vehiculo("P002", "VIN00000000000002", tipo);

        guardar(v1, conductor, "FRENOS", "ALTA", "PENDIENTE", "Los frenos hacen ruido", LocalDateTime.of(2026, 11, 1, 8, 0));
        guardar(v1, conductor, "MOTOR", "CRITICA", "EN_REVISION", "Se apaga en subidas", LocalDateTime.of(2026, 11, 3, 9, 0));
        guardar(v2, conductor, "LLANTAS", "BAJA", "RESUELTA", "Llanta baja", LocalDateTime.of(2026, 10, 20, 7, 30));
        tem.flush();
        tem.clear();
    }

    private UsuarioEntity usuario(String nombre, String apellido, String carnet, String dui, String tel, String correo, RolEntity rol) {
        UsuarioEntity u = new UsuarioEntity();
        u.setNombre(nombre);
        u.setApellido(apellido);
        u.setCarnet(carnet);
        u.setDui(dui);
        u.setTelefono(tel);
        u.setCorreo(correo);
        u.setPasswordhash("hash");
        u.setRol(rol);
        return tem.persist(u);
    }

    private VehiculoEntity vehiculo(String placa, String vin, TipoEntity tipo) {
        VehiculoEntity v = new VehiculoEntity();
        v.setPlaca(placa);
        v.setAnio(2020);
        v.setKilometraje(1000.0);
        v.setNumerovin(vin);
        v.setEstado("Operativo");
        v.setTipo(tipo);
        return tem.persist(v);
    }

    private void guardar(VehiculoEntity v, UsuarioEntity u, String cat, String grav, String estado, String desc, LocalDateTime fecha) {
        FallaEntity f = new FallaEntity();
        f.setVehiculo(v);
        f.setUsuario(u);
        f.setCategoria(cat);
        f.setGravedad(grav);
        f.setEstado(estado);
        f.setDescripcion(desc);
        f.setFechaReporte(fecha);
        if (!"PENDIENTE".equals(estado)) f.setResponsable(tecnico);
        tem.persist(f);
    }

    private final FallaService servicioParaFiltros() {
        return new FallaService(repo, null, null, null, null, null);
    }

    @Test
    @DisplayName("El listado filtra por estado, gravedad, vehículo, fechas y texto, del más reciente al más antiguo")
    void filtrosDelListado() {
        FallaService s = servicioParaFiltros();

        var todas = s.listar(0, 10, null, null, null, null, null, null, null);
        assertEquals(3, todas.getTotalElements());
        assertEquals("MOTOR", todas.getContent().get(0).getCategoria());          // la más reciente primero
        assertEquals("Toyota Hilux", todas.getContent().get(0).getDescripcionVehiculo());
        assertEquals("Carlos Conductor", todas.getContent().get(0).getNombreConductor());
        assertEquals("Tina Tecnico", todas.getContent().get(0).getNombreResponsable());

        assertEquals(1, s.listar(0, 10, "pendiente", null, null, null, null, null, null).getTotalElements());
        assertEquals(1, s.listar(0, 10, null, "critica", null, null, null, null, null).getTotalElements());
        assertEquals(1, s.listar(0, 10, null, null, "LLANTAS", null, null, null, null).getTotalElements());
        assertEquals(2, s.listar(0, 10, null, null, null, v1.getIdVehiculo(), null, null, null).getTotalElements());
        // el día final del rango es inclusivo
        assertEquals(2, s.listar(0, 10, null, null, null, null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3), null).getTotalElements());
        assertEquals(1, s.listar(0, 10, null, null, null, null, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null).getTotalElements());
        // búsqueda por descripción, placa y nombre del conductor
        assertEquals(1, s.listar(0, 10, null, null, null, null, null, null, "SUBIDAS").getTotalElements());
        assertEquals(1, s.listar(0, 10, null, null, null, null, null, null, "p002").getTotalElements());
        assertEquals(3, s.listar(0, 10, null, null, null, null, null, null, "carlos").getTotalElements());
        assertEquals(0, s.listar(0, 10, null, null, null, null, null, null, "no existe").getTotalElements());
    }

    @Test
    @DisplayName("Los comodines % y _ del texto buscado se tratan como caracteres normales")
    void comodinesSeBuscanLiteralmente() {
        FallaService s = servicioParaFiltros();
        assertEquals(0, s.listar(0, 10, null, null, null, null, null, null, "%").getTotalElements());
        assertEquals(0, s.listar(0, 10, null, null, null, null, null, null, "_").getTotalElements());
        assertEquals(0, s.listar(0, 10, null, null, null, null, null, null, "ruid_").getTotalElements());
    }

    @Test
    @DisplayName("La paginación del servidor respeta el tamaño y calcula el total de páginas")
    void paginacion() {
        FallaService s = servicioParaFiltros();
        var pagina = s.listar(1, 2, null, null, null, null, null, null, null);
        assertEquals(3, pagina.getTotalElements());
        assertEquals(2, pagina.getTotalPages());
        assertEquals(1, pagina.getContent().size());
    }

    @Test
    @DisplayName("Mis reportes y el detalle traen las relaciones ya cargadas")
    void relacionesCargadas() {
        List<FallaEntity> propias = repo.findByUsuarioId(conductor.getIdUsuario());
        assertEquals(3, propias.size());
        assertEquals("MOTOR", propias.get(0).getCategoria());
        em.clear();

        FallaEntity f = repo.findAll(PageRequest.of(0, 5, Sort.by("idFalla"))).getContent().get(0);
        FallaEntity detalle = repo.findById(f.getIdFalla()).orElseThrow();
        em.detach(detalle);   // fuera de la sesión no deben quedar proxies sin inicializar
        assertEquals("P001", detalle.getVehiculo().getPlaca());
        assertEquals("Hilux", detalle.getVehiculo().getTipo().getModelo().getNombremodelo());
        assertEquals("Toyota", detalle.getVehiculo().getTipo().getModelo().getMarca().getNombremarca());
        assertEquals("Carlos", detalle.getUsuario().getNombre());
    }

    @Test
    @DisplayName("Los conteos por estado y las fallas graves abiertas alimentan los indicadores")
    void conteos() {
        assertEquals(1, repo.countByEstado("PENDIENTE"));
        assertEquals(1, repo.countByEstado("EN_REVISION"));
        assertEquals(1, repo.countByEstado("RESUELTA"));
        assertEquals(2, repo.countByEstadoInAndGravedadIn(List.of("PENDIENTE", "EN_REVISION"), List.of("ALTA", "CRITICA")));
    }
}
