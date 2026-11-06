package ApiFleetManager.FleetManager.Credito;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import ApiFleetManager.FleetManager.Combustible.Entity.CombustibleEntity;
import ApiFleetManager.FleetManager.Credito.DTO.CreditoResumenMesDTO;
import ApiFleetManager.FleetManager.Credito.DTO.CreditoVehiculoDTO;
import ApiFleetManager.FleetManager.Credito.DTO.CreditoVigenteDTO;
import ApiFleetManager.FleetManager.Credito.Repository.CreditoRepository;
import ApiFleetManager.FleetManager.Credito.Service.CreditoService;
import ApiFleetManager.FleetManager.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import ApiFleetManager.FleetManager.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Marca.Entity.MarcaEntity;
import ApiFleetManager.FleetManager.Modelo.Entity.ModeloEntity;
import ApiFleetManager.FleetManager.Prioridadmantenimiento.Entity.PrioridadmantenimientoEntity;
import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Servicios.Entity.ServicioEntity;
import ApiFleetManager.FleetManager.Taller.Entity.TallerEntity;
import ApiFleetManager.FleetManager.Tipo.Entity.TipoEntity;
import ApiFleetManager.FleetManager.Tipomantenimiento.Entity.TipomantenimientoEntity;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(CreditoService.class)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class CreditoServiceTest {

    @Autowired TestEntityManager em;
    @Autowired CreditoService service;
    @Autowired CreditoRepository repo;

    VehiculoEntity camion;
    VehiculoEntity pickup;
    VehiculoEntity sedan;
    UsuarioEntity admin;
    String actual;

    @BeforeEach
    void sembrar() {
        actual = YearMonth.now().toString();

        MarcaEntity marca = new MarcaEntity();
        marca.setNombremarca("Toyota");
        em.persist(marca);
        ModeloEntity modelo = new ModeloEntity();
        modelo.setNombremodelo("Hilux");
        modelo.setMarca(marca);
        em.persist(modelo);

        camion = vehiculo("C1-001", "Camión", modelo, "VIN00000000000001");
        pickup = vehiculo("P1-002", "Pickup", modelo, "VIN00000000000002");
        sedan = vehiculo("P3-003", "Sedan", modelo, "VIN00000000000003");

        RolEntity rol = new RolEntity();
        rol.setNombrerol("Administrador");
        em.persist(rol);
        admin = new UsuarioEntity();
        admin.setNombre("David");
        admin.setApellido("Siliezar");
        admin.setCarnet("DS202401");
        admin.setDui("03919450-1");
        admin.setTelefono("7368-4994");
        admin.setCorreo("admin@test.com");
        admin.setPasswordhash("x");
        admin.setRol(rol);
        em.persist(admin);

        AsignacionvehiculoEntity asig = new AsignacionvehiculoEntity();
        asig.setUsuario(admin);
        asig.setVehiculo(sedan);
        asig.setFechaasignacion(new Date());
        asig.setObservaciones("CONDUCTOR_ACTUAL");
        em.persist(asig);
        em.flush();
        em.clear();
    }

    private VehiculoEntity vehiculo(String placa, String nombreTipo, ModeloEntity modelo, String vin) {
        TipoEntity tipo = new TipoEntity();
        tipo.setNombretipo(nombreTipo);
        tipo.setModelo(modelo);
        em.persist(tipo);
        VehiculoEntity v = new VehiculoEntity();
        v.setPlaca(placa);
        v.setAnio(2022);
        v.setKilometraje(1000.0);
        v.setNumerovin(vin);
        v.setEstado("Operativo");
        v.setTipo(tipo);
        return em.persist(v);
    }

    private CreditoVehiculoDTO fila(String tipo, String periodo, VehiculoEntity v) {
        Page<CreditoVehiculoDTO> pagina = service.listar(tipo, periodo, v.getPlaca(), 0, 10);
        assertEquals(1, pagina.getTotalElements());
        return pagina.getContent().get(0);
    }

    private BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }

    // ---------------------------------------------------------------- sin credito por defecto

    @Test
    void combustibleSinAsignarEmpiezaEnCeroSinImportarElTipoDeVehiculo() {
        for (VehiculoEntity v : java.util.List.of(camion, pickup, sedan)) {
            CreditoVehiculoDTO dto = fila("Combustible", actual, v);
            assertEquals(0, BigDecimal.ZERO.compareTo(dto.getMonto()));
            assertEquals("sin_asignar", dto.getOrigen());
            assertEquals(0, BigDecimal.ZERO.compareTo(dto.getDisponible()));
        }
    }

    @Test
    void mantenimientoSinAsignarEmpiezaEnCero() {
        CreditoVehiculoDTO dto = fila("Mantenimiento", actual, camion);
        assertEquals(0, BigDecimal.ZERO.compareTo(dto.getMonto()));
        assertEquals("sin_asignar", dto.getOrigen());
    }

    // ---------------------------------------------------------------- asignar / editar / herencia

    @Test
    void asignarCreaElCreditoYLoDevuelveConQuienLoEdito() {
        CreditoVehiculoDTO dto = service.asignar("mantenimiento", camion.getIdVehiculo(), actual, bd("750.5"), "admin@test.com");

        assertEquals("Mantenimiento", dto.getTipo());
        assertEquals(0, bd("750.50").compareTo(dto.getMonto()));
        assertEquals("asignado", dto.getOrigen());
        assertEquals("David Siliezar", dto.getActualizadoPor());
        assertNotNull(dto.getFechaActualizacion());
        assertEquals(1, repo.count());
    }

    @Test
    void editarElMismoMesActualizaLaFilaSinDuplicar() {
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("100"), "admin@test.com");
        CreditoVehiculoDTO dto = service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("250.25"), "admin@test.com");

        assertEquals(0, bd("250.25").compareTo(dto.getMonto()));
        assertEquals(1, repo.count());
        assertEquals(0, bd("250.25").compareTo(fila("Mantenimiento", actual, camion).getMonto()));
    }

    @Test
    void permiteDejarElCreditoEnCero() {
        CreditoVehiculoDTO dto = service.asignar("Combustible", camion.getIdVehiculo(), actual, bd("0"), "admin@test.com");
        assertEquals(0, BigDecimal.ZERO.compareTo(dto.getMonto()));
        assertEquals("asignado", dto.getOrigen());
    }

    @Test
    void elCreditoSeHeredaEnLosMesesSiguientesPeroNoEnLosAnteriores() {
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("500"), "admin@test.com");

        String siguiente = YearMonth.now().plusMonths(3).toString();
        CreditoVehiculoDTO futuro = fila("Mantenimiento", siguiente, camion);
        assertEquals(0, bd("500").compareTo(futuro.getMonto()));
        assertEquals("heredado", futuro.getOrigen());

        String anterior = YearMonth.now().minusMonths(1).toString();
        CreditoVehiculoDTO pasado = fila("Mantenimiento", anterior, camion);
        assertEquals(0, BigDecimal.ZERO.compareTo(pasado.getMonto()));
        assertEquals("sin_asignar", pasado.getOrigen());
    }

    @Test
    void unMesFuturoPuedeTenerSuPropioValorSinAlterarElActual() {
        String futuro = YearMonth.now().plusMonths(2).toString();
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("500"), "admin@test.com");
        service.asignar("Mantenimiento", camion.getIdVehiculo(), futuro, bd("900"), "admin@test.com");

        assertEquals(0, bd("500").compareTo(fila("Mantenimiento", actual, camion).getMonto()));
        assertEquals(0, bd("900").compareTo(fila("Mantenimiento", futuro, camion).getMonto()));
        assertEquals(0, bd("500").compareTo(fila("Mantenimiento", YearMonth.now().plusMonths(1).toString(), camion).getMonto()));
        assertEquals(0, bd("900").compareTo(fila("Mantenimiento", YearMonth.now().plusMonths(5).toString(), camion).getMonto()));
    }

    @Test
    void combustibleYMantenimientoSonIndependientes() {
        service.asignar("Combustible", camion.getIdVehiculo(), actual, bd("333"), "admin@test.com");
        assertEquals(0, bd("333").compareTo(fila("Combustible", actual, camion).getMonto()));
        assertEquals("sin_asignar", fila("Mantenimiento", actual, camion).getOrigen());
    }

    // ---------------------------------------------------------------- validaciones

    @Test
    void rechazaMesesAnteriores() {
        String pasado = YearMonth.now().minusMonths(1).toString();
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.asignar("Mantenimiento", camion.getIdVehiculo(), pasado, bd("10"), "admin@test.com"));
        assertTrue(ex.getMessage().contains("solo lectura"));
        assertEquals(0, repo.count());
    }

    @Test
    void rechazaMasDe24MesesPorAdelanto() {
        String lejano = YearMonth.now().plusMonths(25).toString();
        assertThrows(IllegalArgumentException.class,
                () -> service.asignar("Mantenimiento", camion.getIdVehiculo(), lejano, bd("10"), "admin@test.com"));
        assertDoesNotThrow(() -> service.asignar("Mantenimiento", camion.getIdVehiculo(),
                YearMonth.now().plusMonths(24).toString(), bd("10"), "admin@test.com"));
    }

    @Test
    void rechazaPeriodosMalFormados() {
        for (String malo : new String[]{"2026-13", "2026-00", "26-11", "2026/11", "noviembre", "2026-1", " ", "2026-11-01"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.asignar("Mantenimiento", camion.getIdVehiculo(), malo, bd("10"), "admin@test.com"), malo);
        }
        assertThrows(IllegalArgumentException.class, () -> service.listar("Mantenimiento", "2026-13", "", 0, 10));
    }

    @Test
    void rechazaMontosInvalidos() {
        Integer id = camion.getIdVehiculo();
        assertThrows(IllegalArgumentException.class, () -> service.asignar("Mantenimiento", id, actual, null, "a"));
        assertThrows(IllegalArgumentException.class, () -> service.asignar("Mantenimiento", id, actual, bd("-0.01"), "a"));
        assertThrows(IllegalArgumentException.class, () -> service.asignar("Mantenimiento", id, actual, bd("1000000"), "a"));
        assertThrows(IllegalArgumentException.class, () -> service.asignar("Mantenimiento", id, actual, bd("10.123"), "a"));
        assertDoesNotThrow(() -> service.asignar("Mantenimiento", id, actual, bd("999999.99"), "a"));
        assertDoesNotThrow(() -> service.asignar("Mantenimiento", id, actual, bd("10.100"), "a"));
        assertDoesNotThrow(() -> service.asignar("Mantenimiento", id, actual, bd("1E+2"), "a"));
    }

    @Test
    void rechazaTipoInvalidoYVehiculoInexistente() {
        assertThrows(IllegalArgumentException.class,
                () -> service.asignar("Otro", camion.getIdVehiculo(), actual, bd("10"), "a"));
        assertThrows(IllegalArgumentException.class, () -> service.listar(null, actual, "", 0, 10));
        assertThrows(ResourceNotFoundException.class,
                () -> service.asignar("Mantenimiento", 999999, actual, bd("10"), "a"));
    }

    @Test
    void usuarioDesconocidoNoImpideGuardar() {
        CreditoVehiculoDTO dto = service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("10"), "nadie@test.com");
        assertNull(dto.getActualizadoPor());
    }

    // ---------------------------------------------------------------- gastado / disponible

    @Test
    void gastoDeMantenimientoDelMesRestaDelDisponible() {
        registrarMantenimiento(camion, new Date(), "120.50", "30.00");
        registrarMantenimiento(camion, fechaDeOtroMes(), "999.00");
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("500"), "admin@test.com");

        CreditoVehiculoDTO dto = fila("Mantenimiento", actual, camion);
        assertEquals(0, bd("150.50").compareTo(dto.getGastado()));
        assertEquals(0, bd("349.50").compareTo(dto.getDisponible()));
    }

    @Test
    void disponiblePuedeSerNegativoSiSeExcedeElCredito() {
        registrarMantenimiento(camion, new Date(), "800");
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("500"), "admin@test.com");
        assertEquals(0, bd("-300").compareTo(fila("Mantenimiento", actual, camion).getDisponible()));
    }

    @Test
    void soloLasCargasAprobadasDeCombustibleCuentanComoGasto() {
        service.asignar("Combustible", pickup.getIdVehiculo(), actual, bd("200"), "admin@test.com");
        cargar(pickup, "Aprobado", "40.00");
        cargar(pickup, "Aprobado", "10.50");
        cargar(pickup, "Pendiente", "99.00");
        cargar(pickup, "Rechazado", "77.00");

        CreditoVehiculoDTO dto = fila("Combustible", actual, pickup);
        assertEquals(0, bd("50.50").compareTo(dto.getGastado()));
        assertEquals(0, bd("149.50").compareTo(dto.getDisponible()));
    }

    // ---------------------------------------------------------------- busqueda y paginacion

    @Test
    void buscaPorPlacaMarcaModeloTipoYConductor() {
        assertEquals(1, service.listar("Mantenimiento", actual, "c1-001", 0, 10).getTotalElements());
        assertEquals(3, service.listar("Mantenimiento", actual, "toyota", 0, 10).getTotalElements());
        assertEquals(3, service.listar("Mantenimiento", actual, "HILUX", 0, 10).getTotalElements());
        assertEquals(1, service.listar("Mantenimiento", actual, "pickup", 0, 10).getTotalElements());
        assertEquals(1, service.listar("Mantenimiento", actual, "siliezar", 0, 10).getTotalElements());
        assertEquals(0, service.listar("Mantenimiento", actual, "no-existe", 0, 10).getTotalElements());
        assertEquals(3, service.listar("Mantenimiento", actual, null, 0, 10).getTotalElements());
        assertEquals(3, service.listar("Mantenimiento", actual, "   ", 0, 10).getTotalElements());
    }

    @Test
    void elConductorActualApareceEnLaFila() {
        assertEquals("David Siliezar", fila("Mantenimiento", actual, sedan).getConductor());
        assertNull(fila("Mantenimiento", actual, camion).getConductor());
    }

    @Test
    void paginaYOrdenaPorPlaca() {
        Page<CreditoVehiculoDTO> p0 = service.listar("Mantenimiento", actual, "", 0, 2);
        Page<CreditoVehiculoDTO> p1 = service.listar("Mantenimiento", actual, "", 1, 2);
        assertEquals(3, p0.getTotalElements());
        assertEquals(2, p0.getTotalPages());
        assertEquals(List.of("C1-001", "P1-002"), p0.getContent().stream().map(CreditoVehiculoDTO::getPlaca).toList());
        assertEquals(List.of("P3-003"), p1.getContent().stream().map(CreditoVehiculoDTO::getPlaca).toList());
    }

    @Test
    void limitaElTamanoDePaginaYToleraValoresRaros() {
        assertDoesNotThrow(() -> service.listar("Mantenimiento", actual, "", -5, 0));
        assertDoesNotThrow(() -> service.listar("Mantenimiento", actual, "", 0, 100000));
        assertDoesNotThrow(() -> service.listar("Mantenimiento", actual, "%_'\"; DROP TABLE", 0, 10));
    }

    // ---------------------------------------------------------------- resumen y vigentes

    @Test
    void resumenAnualSumaCreditosHeredadosYGastoPorMes() {
        int anio = YearMonth.now().getYear();
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("500"), "admin@test.com");
        service.asignar("Mantenimiento", pickup.getIdVehiculo(), actual, bd("250"), "admin@test.com");
        registrarMantenimiento(camion, new Date(), "80");

        List<CreditoResumenMesDTO> resumen = service.resumenAnual("Mantenimiento", anio);
        assertEquals(12, resumen.size());
        int mesActual = YearMonth.now().getMonthValue();
        for (CreditoResumenMesDTO m : resumen) {
            BigDecimal esperado = m.getMes() >= mesActual ? bd("750") : BigDecimal.ZERO;
            assertEquals(0, esperado.compareTo(m.getAsignado()), "mes " + m.getMes());
            assertEquals(String.format("%d-%02d", anio, m.getMes()), m.getPeriodo());
        }
        assertEquals(0, bd("80").compareTo(resumen.get(mesActual - 1).getGastado()));
    }

    @Test
    void resumenDeCombustibleSoloSumaLoQueSeAsigno() {
        int anio = YearMonth.now().getYear();
        // Sin asignaciones no hay credito de combustible: todos los meses en cero
        service.resumenAnual("Combustible", anio).forEach(m -> assertEquals(0, BigDecimal.ZERO.compareTo(m.getAsignado()), "mes " + m.getMes()));

        service.asignar("Combustible", camion.getIdVehiculo(), actual, bd("400"), "admin@test.com");
        service.asignar("Combustible", pickup.getIdVehiculo(), actual, bd("200"), "admin@test.com");
        int mesActual = YearMonth.now().getMonthValue();
        for (CreditoResumenMesDTO m : service.resumenAnual("Combustible", anio)) {
            BigDecimal esperado = m.getMes() >= mesActual ? bd("600") : BigDecimal.ZERO;
            assertEquals(0, esperado.compareTo(m.getAsignado()), "mes " + m.getMes());
        }
    }

    @Test
    void resumenValidaElAnio() {
        assertThrows(IllegalArgumentException.class, () -> service.resumenAnual("Mantenimiento", 1999));
        assertThrows(IllegalArgumentException.class, () -> service.resumenAnual("Mantenimiento", 2101));
        assertEquals(12, service.resumenAnual("Mantenimiento", null).size());
    }

    @Test
    void vigentesDevuelveAmbosTiposDelMesActual() {
        service.asignar("Mantenimiento", camion.getIdVehiculo(), actual, bd("640"), "admin@test.com");
        List<CreditoVigenteDTO> vigentes = service.vigentes();
        assertEquals(3, vigentes.size());

        CreditoVigenteDTO c = vigentes.stream().filter(v -> v.getIdVehiculo().equals(camion.getIdVehiculo())).findFirst().orElseThrow();
        assertEquals(0, bd("640").compareTo(c.getMantenimiento()));
        assertEquals("asignado", c.getOrigenMantenimiento());
        assertEquals(0, BigDecimal.ZERO.compareTo(c.getCombustible()));
        assertEquals("sin_asignar", c.getOrigenCombustible());

        CreditoVigenteDTO p = vigentes.stream().filter(v -> v.getIdVehiculo().equals(pickup.getIdVehiculo())).findFirst().orElseThrow();
        assertEquals("sin_asignar", p.getOrigenMantenimiento());
    }

    @Test
    void vigentesIncluyeElGastoDelMesDeAmbosTipos() {
        registrarMantenimiento(camion, new Date(), "120.50", "30");
        registrarMantenimiento(camion, fechaDeOtroMes(), "999");
        cargar(camion, "Aprobado", "45.25");
        cargar(camion, "Pendiente", "500");

        CreditoVigenteDTO c = service.vigentes().stream()
                .filter(v -> v.getIdVehiculo().equals(camion.getIdVehiculo())).findFirst().orElseThrow();
        assertEquals(0, bd("150.50").compareTo(c.getGastoMantenimiento()));
        assertEquals(0, bd("45.25").compareTo(c.getGastoCombustible()));

        CreditoVigenteDTO p = service.vigentes().stream()
                .filter(v -> v.getIdVehiculo().equals(pickup.getIdVehiculo())).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(p.getGastoMantenimiento()));
        assertEquals(0, BigDecimal.ZERO.compareTo(p.getGastoCombustible()));
    }

    @Test
    void resumenPorVehiculoOrdenaPorGastoYOmiteLosVehiculosSinMovimiento() {
        registrarMantenimiento(pickup, new Date(), "300");
        registrarMantenimiento(camion, new Date(), "50");
        service.asignar("Mantenimiento", sedan.getIdVehiculo(), actual, bd("80"), "admin@test.com");

        List<CreditoVehiculoDTO> resumen = service.resumenPorVehiculo("Mantenimiento", actual);
        assertEquals(List.of("P1-002", "C1-001", "P3-003"), resumen.stream().map(CreditoVehiculoDTO::getPlaca).toList());
        assertEquals(0, bd("300").compareTo(resumen.get(0).getGastado()));
        assertEquals("Toyota", resumen.get(0).getMarca());

        // Combustible: ninguno tiene credito ni gasto este mes, asi que no aparece nadie; con un credito asignado aparece solo ese
        assertTrue(service.resumenPorVehiculo("Combustible", actual).isEmpty());
        service.asignar("Combustible", camion.getIdVehiculo(), actual, bd("120"), "admin@test.com");
        assertEquals(List.of("C1-001"), service.resumenPorVehiculo("Combustible", actual).stream().map(CreditoVehiculoDTO::getPlaca).toList());
        // Mes sin credito ni gasto de mantenimiento: vacio
        assertTrue(service.resumenPorVehiculo("Mantenimiento", YearMonth.now().minusMonths(6).toString()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.resumenPorVehiculo("Otro", actual));
    }

    // ---------------------------------------------------------------- helpers de datos

    private Date fechaDeOtroMes() {
        return Date.from(YearMonth.now().minusMonths(2).atDay(10).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
    }

    private void registrarMantenimiento(VehiculoEntity v, Date fecha, String... costos) {
        TallerEntity taller = new TallerEntity();
        taller.setNombretaller("Taller " + (int) (Math.random() * 1_000_000));
        taller.setDireccion("Dir " + (int) (Math.random() * 1_000_000));
        taller.setResponsable("Resp");
        taller.setTelefonotaller("2222-" + (int) (1000 + Math.random() * 8999));
        em.persist(taller);
        EstadomantenimientoEntity estado = new EstadomantenimientoEntity();
        estado.setNombreestado("E" + (int) (Math.random() * 1_000_000));
        em.persist(estado);
        PrioridadmantenimientoEntity prioridad = new PrioridadmantenimientoEntity();
        prioridad.setNombreprioridad("P" + (int) (Math.random() * 1_000_000));
        em.persist(prioridad);
        TipomantenimientoEntity tipo = new TipomantenimientoEntity();
        tipo.setNombretipom("Preventivo");
        em.persist(tipo);
        ServicioEntity servicio = new ServicioEntity();
        servicio.setNombremantenimiento("S" + (int) (Math.random() * 1_000_000));
        servicio.setCosto(0.0);
        em.persist(servicio);

        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        r.setFechaentrada(fecha);
        r.setEstadoMantenimiento(estado);
        r.setPrioridad(prioridad);
        r.setVehiculo(em.find(VehiculoEntity.class, v.getIdVehiculo()));
        r.setTaller(taller);
        r.setTipoMantenimiento(tipo);
        em.persist(r);
        for (String costo : costos) {
            DetallemantenimientoEntity d = new DetallemantenimientoEntity();
            d.setCantidad(1);
            d.setCosto(Double.valueOf(costo));
            d.setRegistroMantenimiento(r);
            d.setServicio(servicio);
            em.persist(d);
        }
        em.flush();
        em.clear();
    }

    private void cargar(VehiculoEntity v, String estado, String costo) {
        CombustibleEntity c = new CombustibleEntity();
        c.setGalonestotales(5.0);
        c.setFechacarga(new Date());
        c.setCosto(Double.valueOf(costo));
        c.setImagenfactura("http://x/f.png");
        c.setTipocombustible("Diésel");
        c.setEstado(estado);
        c.setVehiculo(em.find(VehiculoEntity.class, v.getIdVehiculo()));
        c.setUsuario(em.find(UsuarioEntity.class, admin.getIdUsuario()));
        em.persist(c);
        em.flush();
        em.clear();
    }
}
