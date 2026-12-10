package Api.Cocesna.ReporteCombustible;

import Api.Cocesna.Combustible.Entity.CombustibleEntity;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Marca.Entity.MarcaEntity;
import Api.Cocesna.Modelo.Entity.ModeloEntity;
import Api.Cocesna.ReporteCombustible.Repository.AjusteLiquidacionRepository;
import Api.Cocesna.ReporteCombustible.Service.LiquidacionService;
import Api.Cocesna.ReporteCombustible.Service.ReporteCombustibleService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Tipo.Entity.TipoEntity;
import Api.Cocesna.Uso.Entity.UsoConductorEntity;
import Api.Cocesna.Uso.Entity.UsoVehiculoEntity;
import Api.Cocesna.Uso.Repository.UsoVehiculoRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vale.Repository.SolicitudValeRepository;
import Api.Cocesna.ValeControl.Repository.ValeRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Medición de velocidad de los reportes de combustible y del cuadre de liquidación con datos de prueba
 * (30 vehículos, 12 meses). Cuenta consultas, filas cargadas y tiempo, e imprime una huella de los resultados
 * para comprobar que la optimización no cambia ningún número. Las huellas de abajo se tomaron ANTES del cambio.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reporte_velocidad;MODE=Oracle;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReporteVelocidadMedicionTest {

    private static final int VEHICULOS = 30;
    private static final YearMonth PRIMER_MES = YearMonth.of(2025, 11);
    private static final int MESES = 12;
    private static final YearMonth MES = YearMonth.of(2026, 9);

    @Autowired private TestEntityManager tem;
    @Autowired private EntityManagerFactory emf;
    @Autowired private FacturaCombustibleRepository facturaRepo;
    @Autowired private CombustibleRepository combustibleRepo;
    @Autowired private UsoVehiculoRepository usoRepo;
    @Autowired private AjusteLiquidacionRepository ajusteRepo;
    @Autowired private VehiculoRepository vehiculoRepo;
    @Autowired private UsuarioRepository usuarioRepo;

    private static Date fecha(LocalDate d, int hora) {
        return Date.from(d.atTime(hora, 0).atZone(ZoneId.systemDefault()).toInstant());
    }

    private void sembrar() {
        Random azar = new Random(20261130L);
        RolEntity rol = new RolEntity();
        rol.setNombrerol("Técnico de Mantenimiento");
        tem.persist(rol);
        UsuarioEntity[] personas = new UsuarioEntity[6];
        for (int i = 0; i < personas.length; i++) {
            UsuarioEntity u = new UsuarioEntity();
            u.setNombre("N" + i); u.setApellido("A" + i); u.setCarnet("C" + i); u.setDui("0000000" + i + "-0");
            u.setTelefono("7000-000" + i); u.setCorreo("p" + i + "@test.com"); u.setPasswordhash("hash"); u.setRol(rol);
            personas[i] = tem.persist(u);
        }
        MarcaEntity marca = new MarcaEntity(); marca.setNombremarca("Toyota"); tem.persist(marca);
        ModeloEntity modelo = new ModeloEntity(); modelo.setNombremodelo("Hilux"); modelo.setMarca(marca); tem.persist(modelo);
        TipoEntity tipo = new TipoEntity(); tipo.setNombretipo("Pickup"); tipo.setModelo(modelo); tem.persist(tipo);
        SitioEntity[] sitios = new SitioEntity[5];
        for (int i = 0; i < sitios.length; i++) {
            SitioEntity s = new SitioEntity(); s.setNombre("Sitio " + i); s.setCuentaContable("610600000" + i);
            s.setCentroCosto("41322" + i); s.setOrdenReporte(i);
            sitios[i] = tem.persist(s);
        }
        int nFactura = 0;
        for (int v = 0; v < VEHICULOS; v++) {
            VehiculoEntity veh = new VehiculoEntity();
            veh.setPlaca(String.format("P%03d", v)); veh.setAnio(2020); veh.setKilometraje(10000.0);
            veh.setNumerovin(String.format("VIN%014d", v)); veh.setEstado("Operativo"); veh.setTipo(tipo);
            tem.persist(veh);
            int km = 10000 + v * 100;
            for (int m = 0; m < MESES; m++) {
                YearMonth ym = PRIMER_MES.plusMonths(m);
                // dos llenados por mes; algunos con km de factura, otros medidos por odómetro
                for (int f = 0; f < 2; f++) {
                    LocalDate dia = ym.atDay(f == 0 ? 3 + azar.nextInt(5) : 17 + azar.nextInt(8));
                    boolean conKm = azar.nextBoolean();
                    FacturaCombustibleEntity fa = new FacturaCombustibleEntity();
                    fa.setNumeroFactura("F" + (++nFactura)); fa.setFechaEmision(dia); fa.setVehiculo(veh);
                    BigDecimal gal = BigDecimal.valueOf(8 + azar.nextInt(8)).add(new BigDecimal("0.1234"));
                    fa.setGalones(gal); fa.setPrecioGalon(new BigDecimal("4.1239"));
                    fa.setFovial(new BigDecimal("1.0000")); fa.setCotrans(new BigDecimal("0.5000"));
                    fa.setTotal(gal.multiply(new BigDecimal("4.40")).setScale(2, java.math.RoundingMode.HALF_UP));
                    // a veces se liquida en el mes siguiente (regla de mesDelViaje)
                    fa.setMesLiquidacion((dia.getDayOfMonth() > 22 ? ym.plusMonths(1) : ym).toString());
                    if (conKm) { fa.setKmInicial((double) km); fa.setKmFinal((double) km + 250 + azar.nextInt(80)); }
                    tem.persist(fa);
                    CombustibleEntity c = new CombustibleEntity();
                    c.setFechacarga(fecha(dia, 9)); c.setCosto(40.0); c.setKmOdometro((double) km);
                    c.setImagenfactura("x.jpg"); c.setVehiculo(veh); c.setUsuario(personas[v % personas.length]);
                    tem.persist(c);
                }
                // quince viajes por mes, cada uno con dos conductores
                for (int t = 0; t < 15; t++) {
                    LocalDate dia = ym.atDay(1 + (t * 2) % ym.lengthOfMonth());
                    int recorrido = 10 + azar.nextInt(40);
                    UsoVehiculoEntity u = new UsoVehiculoEntity();
                    u.setVehiculo(veh); u.setSitio(sitios[azar.nextInt(sitios.length)]);
                    u.setKmSalida(km); u.setKmLlegada(km + recorrido); km += recorrido;
                    u.setFechaSalida(fecha(dia, 7)); u.setFechaLlegada(fecha(dia, 15));
                    u.setNivelCombustibleSalida("3/4"); u.setNivelCombustibleLlegada("1/2");
                    u.setEstado(UsoVehiculoEntity.CERRADO); u.setUsuarioRegistro(personas[0]);
                    for (int k = 0; k < 2; k++) {
                        UsoConductorEntity uc = new UsoConductorEntity();
                        uc.setUso(u); uc.setUsuario(personas[(t + k) % personas.length]); uc.setIniciales("Alfa Bravo");
                        u.getConductores().add(uc);
                    }
                    tem.persist(u);
                }
            }
            tem.flush();
            tem.clear();
        }
    }

    private record Medida(String nombre, long consultas, long entidades, long ms, String huella) {}

    private Medida medir(String nombre, Supplier<Object> llamada) throws Exception {
        tem.clear();
        Statistics st = emf.unwrap(SessionFactory.class).getStatistics();
        st.clear();
        long t0 = System.nanoTime();
        Object r = llamada.get();
        long ms = (System.nanoTime() - t0) / 1_000_000;
        String huella = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(String.valueOf(r).getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        Medida m = new Medida(nombre, st.getPrepareStatementCount(), st.getEntityLoadCount(), ms, huella);
        System.out.printf("MEDICION %-22s consultas=%4d filas(entidades)=%7d tiempo=%5d ms huella=%s%n", m.nombre, m.consultas, m.entidades, m.ms, m.huella);
        return m;
    }

    @Test
    @DisplayName("Medición: reportes de combustible y cuadre de liquidación (mismos resultados antes y después)")
    void medir() throws Exception {
        sembrar();
        ReporteCombustibleService reportes = new ReporteCombustibleService(facturaRepo, combustibleRepo, usoRepo, ajusteRepo, 10, "1330000004");
        SolicitudValeRepository solicitudRepo = mock(SolicitudValeRepository.class);
        when(solicitudRepo.aprobadoEntre(any(), any())).thenReturn(BigDecimal.ZERO);
        ValeRepository valeRepo = mock(ValeRepository.class);
        when(valeRepo.usadosDelMes(any(), any(), any())).thenReturn(List.<Object[]>of(new Object[]{0L, 0L}));
        LiquidacionService liquidacion = new LiquidacionService(reportes, ajusteRepo, solicitudRepo, vehiculoRepo, usuarioRepo, valeRepo, facturaRepo);

        // calentamiento (la primera llamada incluye la preparación de Hibernate)
        reportes.cuadre(MES);

        List<Medida> medidas = List.of(
                medir("medicion", () -> reportes.medicion(MES)),
                medir("sitios", () -> reportes.sitios(MES)),
                medir("cuadre (km)", () -> reportes.cuadre(MES)),
                medir("niveles", () -> reportes.niveles(MES)),
                medir("rendimiento (mes)", () -> reportes.rendimiento("mes", MES.atDay(15))),
                medir("cuadre de liquidacion", () -> liquidacion.cuadre(MES, null)));

        // Huellas de los resultados tomadas con el código ANTERIOR a la optimización: deben ser idénticas.
        java.util.Map<String, String> antes = java.util.Map.of(
                "medicion", HUELLA_MEDICION,
                "sitios", HUELLA_SITIOS,
                "cuadre (km)", HUELLA_CUADRE,
                "niveles", HUELLA_NIVELES,
                "rendimiento (mes)", HUELLA_RENDIMIENTO,
                "cuadre de liquidacion", HUELLA_LIQUIDACION);
        for (Medida m : medidas) {
            String esperada = antes.get(m.nombre());
            if (!esperada.isEmpty()) assertEquals(esperada, m.huella(), "Cambió el resultado de " + m.nombre());
        }
    }

    // Huellas actualizadas el 10/12/2026 por la regla de viajes pendientes de factura (sitios, cuadre, niveles y liquidación cambian a propósito).
    // Antes (30/11/2026): Antes: liquidación 18 consultas, sitios 7.
    private static final String HUELLA_MEDICION = "a89eb3247f6f867c";
    private static final String HUELLA_SITIOS = "18bd36775cd97497";
    private static final String HUELLA_CUADRE = "22ec7fa30bd93ce5";
    private static final String HUELLA_NIVELES = "e43a47012d8cb0f9";
    private static final String HUELLA_RENDIMIENTO = "c1de719731b7f1ba";
    private static final String HUELLA_LIQUIDACION = "84e273c1f8bf8ebe";
}
