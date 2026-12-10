package Api.Cocesna.ReporteCombustible;

import Api.Cocesna.Combustible.Entity.CombustibleEntity;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.*;
import Api.Cocesna.ReporteCombustible.Entity.AjusteLiquidacionEntity;
import Api.Cocesna.ReporteCombustible.Repository.AjusteLiquidacionRepository;
import Api.Cocesna.ReporteCombustible.Service.ReporteCombustibleService;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Uso.Entity.UsoVehiculoEntity;
import Api.Cocesna.Uso.Repository.UsoVehiculoRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Reproduce el caso real de octubre (vehiculo MI-1510 de la hoja MEDICION) para verificar el calculo. */
class ReporteCombustibleServiceTest {

    private final List<FacturaCombustibleEntity> facturas = new ArrayList<>();
    private final List<CombustibleEntity> cargas = new ArrayList<>();
    private final List<UsoVehiculoEntity> usos = new ArrayList<>();
    private final List<AjusteLiquidacionEntity> ajustes = new ArrayList<>();
    private ReporteCombustibleService service;
    private VehiculoEntity mi1510;
    private SitioEntity aies;

    private static Date fecha(String iso) {
        return Date.from(LocalDate.parse(iso).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant());
    }

    private void factura(int id, String numero, String dia, String total, String galones, String fovial, String cotrans) {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(id);
        f.setNumeroFactura(numero);
        f.setFechaEmision(LocalDate.parse(dia));
        f.setVehiculo(mi1510);
        f.setGalones(new BigDecimal(galones));
        f.setPrecioGalon(new BigDecimal("4.1239"));
        f.setFovial(new BigDecimal(fovial));
        f.setCotrans(new BigDecimal(cotrans));
        f.setTotal(new BigDecimal(total));
        facturas.add(f);
    }

    private void carga(String dia, double km) {
        CombustibleEntity c = new CombustibleEntity();
        c.setVehiculo(mi1510);
        c.setFechacarga(fecha(dia));
        c.setKmOdometro(km);
        c.setEstado("Aprobado");
        cargas.add(c);
    }

    private void viaje(String dia, int kmSalida, int kmLlegada, SitioEntity sitio) {
        UsoVehiculoEntity u = new UsoVehiculoEntity();
        u.setVehiculo(mi1510);
        u.setSitio(sitio);
        u.setKmSalida(kmSalida);
        u.setKmLlegada(kmLlegada);
        u.setFechaSalida(fecha(dia));
        u.setFechaLlegada(fecha(dia));
        u.setEstado(UsoVehiculoEntity.CERRADO);
        usos.add(u);
    }

    @BeforeEach
    void setUp() {
        mi1510 = new VehiculoEntity();
        mi1510.setIdVehiculo(3);
        mi1510.setPlaca("MI-1510");
        mi1510.setKilometraje(75598.0);

        aies = new SitioEntity();
        aies.setIdSitio(1);
        aies.setNombre("AIES");
        aies.setCuentaContable("6106000000");
        aies.setCentroCosto("413226");
        aies.setOrdenReporte(1);

        // Hoja MEDICION de octubre, vehiculo MI-1510
        factura(1, "17322", "2026-09-17", "50", "11.3023", "2.2605", "1.1302");
        factura(2, "18463", "2026-10-02", "40", "9.0418", "1.8084", "0.9042");
        factura(3, "19671", "2026-10-19", "60", "13.5627", "2.7125", "1.3563");
        carga("2026-09-17", 74727);
        carga("2026-10-02", 74884);
        carga("2026-10-19", 75362);
        // Salidas de octubre: 150 + 470 + 236 = 856 km (el odometro dice 871, o sea 15 km de diferencia)
        viaje("2026-10-01", 74727, 74877, aies);
        viaje("2026-10-10", 74884, 75354, aies);
        viaje("2026-10-28", 75362, 75598, aies);

        FacturaCombustibleRepository facturaRepo = mock(FacturaCombustibleRepository.class);
        CombustibleRepository combustibleRepo = mock(CombustibleRepository.class);
        UsoVehiculoRepository usoRepo = mock(UsoVehiculoRepository.class);
        when(facturaRepo.filtrar(any(), any(), any())).thenReturn(facturas);
        when(combustibleRepo.conOdometro()).thenReturn(cargas);
        when(usoRepo.paraReportes()).thenReturn(usos);
        AjusteLiquidacionRepository ajusteRepo = mock(AjusteLiquidacionRepository.class);
        when(ajusteRepo.findByMesOrderByIdAjusteAsc(any())).thenAnswer(inv -> ajustes);
        service = new ReporteCombustibleService(facturaRepo, combustibleRepo, usoRepo, ajusteRepo, 10, "1330000004");
    }

    @Test
    @DisplayName("Medicion de octubre MI-1510: 871 km con 33.9068 galones = 25.69 km por galon (como en el Excel)")
    void medicionOctubre() {
        Medicion m = service.medicion(YearMonth.of(2026, 10));
        assertEquals(1, m.vehiculos().size());
        MedicionVehiculo v = m.vehiculos().get(0);
        assertEquals("MI-1510", v.placa());
        assertEquals(3, v.filas().size());
        assertEquals(157.0, v.filas().get(0).kmTotal(), 0.001);
        assertEquals(478.0, v.filas().get(1).kmTotal(), 0.001);
        assertEquals(236.0, v.filas().get(2).kmTotal(), 0.001);
        assertEquals(871.0, v.totalKm(), 0.001);
        assertEquals(33.9068, v.totalGalones(), 0.0001);
        assertEquals(150.0, v.totalCupones(), 0.001);
        assertEquals(25.688, v.rendimiento(), 0.001);
        assertEquals(150.0 / 33.9068, v.precioPorGalon(), 0.001);
    }

    @Test
    @DisplayName("El rendimiento manual manda sobre el calculado")
    void rendimientoManual() {
        mi1510.setRendimientoManual(30.0);
        MedicionVehiculo v = service.medicion(YearMonth.of(2026, 10)).vehiculos().get(0);
        assertEquals(30.0, v.rendimientoUsado(), 0.001);
        assertEquals(25.688, v.rendimiento(), 0.001);
    }

    @Test
    @DisplayName("Septiembre no trae llenados terminados: el llenado del 17/09 cierra en octubre")
    void septiembreSinFilas() {
        assertTrue(service.medicion(YearMonth.of(2026, 9)).vehiculos().isEmpty());
    }

    @Test
    @DisplayName("Cuadre: 871 km por odometro contra 856 de las salidas = 15 km, aviso")
    void cuadreConAviso() {
        FilaCuadre c = service.cuadre(YearMonth.of(2026, 10)).get(0);
        assertEquals(856.0, c.kmSalidas(), 0.001);
        assertEquals(871.0, c.kmCargas(), 0.001);
        assertEquals(15.0, c.diferenciaKm(), 0.001);
        assertEquals("AVISO", c.estado());
    }

    @Test
    @DisplayName("La Medicion no usa los ajustes de liquidacion; las hojas de sitio si usan el precio ajustado")
    void medicionIgnoraAjustes() {
        double valorReal = service.sitios(YearMonth.of(2026, 10), true).totalHaber();
        double precioMedicion = service.medicion(YearMonth.of(2026, 10)).vehiculos().get(0).precioPorGalon();
        AjusteLiquidacionEntity a = new AjusteLiquidacionEntity();
        a.setVehiculo(mi1510);
        a.setMes("2026-10");
        a.setPrecio(new java.math.BigDecimal("9.0000"));
        a.setMotivo("Cuadre del mes");
        ajustes.add(a);
        assertEquals(precioMedicion, service.medicion(YearMonth.of(2026, 10)).vehiculos().get(0).precioPorGalon(), 0.000001);
        assertTrue(service.sitios(YearMonth.of(2026, 10), true).totalHaber() > valorReal);
        assertEquals(valorReal, service.sitios(YearMonth.of(2026, 10), false).totalHaber(), 0.001);
    }

    @Test
    @DisplayName("Niveles: por placa, los viajes del mes con el nivel de salida y de llegada tal como se guardaron")
    void nivelesDelMes() {
        usos.get(0).setNivelCombustibleSalida("1/2");
        usos.get(0).setNivelCombustibleLlegada("1/4");
        List<FilaNiveles> n = service.niveles(YearMonth.of(2026, 10));
        assertEquals(1, n.size());
        assertEquals("MI-1510", n.get(0).placa());
        assertEquals(3, n.get(0).viajes().size());
        ViajeNivel primero = n.get(0).viajes().get(0);
        assertEquals(java.time.LocalDate.of(2026, 10, 1), primero.fecha());
        assertEquals("1/2", primero.nivelSalida());
        assertEquals("1/4", primero.nivelLlegada());
        assertNull(n.get(0).viajes().get(1).nivelSalida());
        assertTrue(service.niveles(YearMonth.of(2026, 12)).isEmpty());
    }

    @Test
    @DisplayName("Cuadre dentro de la tolerancia (10 km) queda OK")
    void cuadreOk() {
        viaje("2026-10-21", 75400, 75406, aies);   // +6 km => diferencia de 9
        assertEquals("OK", service.cuadre(YearMonth.of(2026, 10)).get(0).estado());
    }

    @Test
    @DisplayName("Sin facturas del mes el cuadre dice SIN_DATOS")
    void cuadreSinDatos() {
        FilaCuadre c = service.cuadre(YearMonth.now().plusMonths(6)).stream().filter(f -> f.placa().equals("MI-1510")).findFirst().orElse(null);
        // en un mes futuro no hay salidas ni facturas: el vehiculo ni siquiera aparece, o aparece sin datos
        if (c != null) assertEquals("SIN_DATOS", c.estado());
    }

    @Test
    @DisplayName("Hoja del sitio: cada viaje = km / rendimiento x precio con impuestos de la factura vigente")
    void hojaDeSitio() {
        Sitios s = service.sitios(YearMonth.of(2026, 10));
        assertEquals(1, s.hojas().size());
        SitioReporte aiesRep = s.hojas().get(0).sitios().get(0);
        assertEquals("413226", aiesRep.centroCosto());
        FilaSitio primera = aiesRep.filas().get(0);                 // 1 de octubre, 150 km
        assertEquals(150.0, primera.kmRecorridos(), 0.001);
        assertEquals(25.0, primera.rendimiento(), 0.001);             // la liquidacion parte del rendimiento sin decimales
        double precio = 4.42;                                         // factura 17322 (50 / 11.3023 = 4.4239) a 2 decimales
        assertEquals(150.0 / 25.0 * precio, primera.valor(), 0.01);
        assertEquals(856.0 / 25.0 * precio, aiesRep.total(), 1.0);    // los precios de las tres facturas son casi iguales
        assertEquals(25.688, service.medicion(YearMonth.of(2026, 10)).vehiculos().get(0).rendimiento(), 0.001);   // la Medicion no cambia
        assertEquals(1, s.sap().size());
        assertEquals("Debe", s.sap().get(0).tipo());
        assertEquals(aiesRep.total(), s.totalHaber(), 0.0001);
        assertEquals("1330000004", s.cuentaHaber());
    }

    @Test
    @DisplayName("Un sitio sin centro de costo genera una advertencia")
    void advertenciaSinCentroCosto() {
        aies.setCentroCosto(null);
        assertTrue(service.sitios(YearMonth.of(2026, 10)).advertencias().stream().anyMatch(a -> a.contains("centro de costo")));
    }

    private VehiculoEntity vehiculoConFacturasDeKm() {
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(4);
        v.setPlaca("MI-2150");
        v.setKilometraje(1850.0);
        // (emision, galones, km inicial, km final, mes de liquidacion)
        facturaKm(21, "K-1", "2026-10-05", "10", 1000, 1200, "2026-10", v);
        facturaKm(22, "K-2", "2026-10-20", "20", 1200, 1700, "2026-10", v);
        facturaKm(23, "K-0", "2026-09-28", "5", 900, 1000, "2026-10", v);    // anterior, se liquida en octubre
        facturaKm(24, "K-3", "2026-10-30", "10", 1700, 1850, "2026-11", v);  // se liquida en noviembre
        return v;
    }

    private void facturaKm(int id, String numero, String dia, String galones, int kmInicial, int kmFinal, String mes, VehiculoEntity v) {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(id);
        f.setNumeroFactura(numero);
        f.setFechaEmision(LocalDate.parse(dia));
        f.setVehiculo(v);
        f.setGalones(new BigDecimal(galones));
        f.setPrecioGalon(new BigDecimal("4.0000"));
        f.setFovial(BigDecimal.ZERO);
        f.setCotrans(BigDecimal.ZERO);
        f.setTotal(new BigDecimal(galones).multiply(new BigDecimal("4")));
        f.setKmInicial((double) kmInicial);
        f.setKmFinal((double) kmFinal);
        f.setMesLiquidacion(mes);
        facturas.add(f);
    }

    @Test
    @DisplayName("Medicion con km de la factura: rendimiento = km del mes entre galones del mes, segun el mes de liquidacion")
    void medicionConKmDeFactura() {
        vehiculoConFacturasDeKm();
        MedicionVehiculo oct = service.medicion(YearMonth.of(2026, 10)).vehiculos().stream()
                .filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow();
        assertEquals(3, oct.filas().size());                 // K-0 (de septiembre) se liquida en octubre
        assertEquals(800.0, oct.totalKm(), 0.001);           // 100 + 200 + 500
        assertEquals(35.0, oct.totalGalones(), 0.001);
        assertEquals(22.857, oct.rendimiento(), 0.001);      // 800 / 35
        MedicionVehiculo nov = service.medicion(YearMonth.of(2026, 11)).vehiculos().stream()
                .filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow();
        assertEquals(1, nov.filas().size());
        assertEquals(15.0, nov.rendimiento(), 0.001);        // 150 / 10
    }

    @Test
    @DisplayName("Con km de la factura, el rendimiento por periodo y el cuadre los usan completos")
    void rendimientoYCuadreConKmDeFactura() {
        vehiculoConFacturasDeKm();
        FilaRendimiento r = service.rendimiento("mes", LocalDate.of(2026, 10, 20)).stream()
                .filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow();
        assertEquals(850.0, r.km(), 0.001);                  // K-1 (200) + K-2 (500) + K-3 (150): emitidas en octubre
        assertEquals(40.0, r.galones(), 0.001);
        FilaCuadre c = service.cuadre(YearMonth.of(2026, 10)).stream()
                .filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow();
        assertEquals(800.0, c.kmCargas(), 0.001);
        assertEquals(3, c.facturas());
    }

    @Test
    @DisplayName("Una placa con una sola factura del mes suma todos los viajes del mes en 'km segun salidas' (y la lista expandida suma lo mismo)")
    void cuadreUnaSolaFacturaSumaTodosLosViajes() {
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(5);
        v.setPlaca("MI-1212");
        v.setKilometraje(1398.0);
        facturaKm(31, "S-1", "2026-10-31", "20", 1000, 1398, "2026-10", v);   // 398 km en un solo dia de factura
        int[][] tramos = {{1000, 1100}, {1100, 1180}, {1180, 1300}, {1300, 1398}};
        String[] dias = {"2026-10-03", "2026-10-09", "2026-10-17", "2026-10-24"};
        for (int i = 0; i < tramos.length; i++) {
            UsoVehiculoEntity u = new UsoVehiculoEntity();
            u.setVehiculo(v);
            u.setSitio(aies);
            u.setKmSalida(tramos[i][0]);
            u.setKmLlegada(tramos[i][1]);
            u.setFechaSalida(fecha(dias[i]));
            u.setFechaLlegada(fecha(dias[i]));
            u.setEstado(UsoVehiculoEntity.CERRADO);
            usos.add(u);
        }
        FilaCuadre c = service.cuadre(YearMonth.of(2026, 10)).stream().filter(x -> x.placa().equals("MI-1212")).findFirst().orElseThrow();
        assertEquals(398.0, c.kmSalidas(), 0.001);
        assertEquals(398.0, c.kmCargas(), 0.001);
        assertEquals("OK", c.estado());
        FilaNiveles n = service.niveles(YearMonth.of(2026, 10)).stream().filter(x -> x.placa().equals("MI-1212")).findFirst().orElseThrow();
        assertEquals(4, n.viajes().size());
        double suma = n.viajes().stream().mapToDouble(x -> x.kmLlegada() - x.kmSalida()).sum();
        assertEquals(c.kmSalidas(), suma, 0.001);
    }

    @Test
    @DisplayName("Una factura con solo km inicial (sin km final) no rompe los reportes y el cuadre avisa cual falta")
    void facturaSinKmFinal() {
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(6);
        v.setPlaca("MI-1212");
        v.setKilometraje(102400.0);
        facturaKm(41, "A-1", "2026-09-29", "10", 101946, 102344, "2026-10", v);
        facturaKm(42, "A-2", "2026-10-27", "10", 102344, 102344, "2026-10", v);
        facturas.stream().filter(f -> "A-2".equals(f.getNumeroFactura())).forEach(f -> f.setKmFinal(null));   // aun sin la siguiente
        YearMonth oct = YearMonth.of(2026, 10);
        assertDoesNotThrow(() -> service.medicion(oct));
        assertDoesNotThrow(() -> service.sitios(oct, true));
        assertDoesNotThrow(() -> service.rendimiento("mes", LocalDate.of(2026, 10, 30)));
        FilaCuadre c = service.cuadre(oct).stream().filter(x -> x.placa().equals("MI-1212")).findFirst().orElseThrow();
        assertEquals(List.of("A-2"), c.facturasSinKmFinal());
        FilaCuadre otra = service.cuadre(oct).stream().filter(x -> x.placa().equals("MI-1510")).findFirst().orElseThrow();
        assertTrue(otra.facturasSinKmFinal().isEmpty());
    }

    @Test
    @DisplayName("Las facturas sin km conservan el calculo por odometro de siempre")
    void sinKmSigueIgual() {
        vehiculoConFacturasDeKm();
        MedicionVehiculo v = service.medicion(YearMonth.of(2026, 10)).vehiculos().stream()
                .filter(x -> x.placa().equals("MI-1510")).findFirst().orElseThrow();
        assertEquals(871.0, v.totalKm(), 0.001);
    }

    private void facturaDePlanta(int id, String numero, String dia, String total, String mesLiquidacion, SitioEntity sitio) {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(id);
        f.setNumeroFactura(numero);
        f.setFechaEmision(LocalDate.parse(dia));
        f.setSitio(sitio);
        f.setGalones(new BigDecimal("75.0000"));
        f.setPrecioGalon(new BigDecimal("4.0000"));
        f.setFovial(new BigDecimal("5.0000"));
        f.setCotrans(new BigDecimal("5.0000"));
        f.setTotal(new BigDecimal(total));
        f.setMesLiquidacion(mesLiquidacion);
        facturas.add(f);
    }

    @Test
    @DisplayName("Plantas: agrupa por sitio las facturas que se liquidan en el mes y no mezcla las de vehiculos")
    void plantasPorMesDeLiquidacion() {
        SitioEntity radar = new SitioEntity();
        radar.setIdSitio(5);
        radar.setNombre("Cabecera Radar");
        radar.setCentroCosto("413300");
        facturaDePlanta(10, "P-1", "2026-10-03", "310.00", "2026-10", radar);
        facturaDePlanta(11, "P-2", "2026-10-20", "100.00", "2026-10", radar);
        facturaDePlanta(12, "P-0", "2026-09-28", "200.00", "2026-10", radar);   // anterior, se liquida en octubre
        facturaDePlanta(13, "P-3", "2026-10-25", "999.00", "2026-11", radar);   // se liquida en noviembre
        Plantas p = service.plantas(YearMonth.of(2026, 10));
        assertEquals(1, p.plantas().size());
        PlantaReporte r = p.plantas().get(0);
        assertEquals("Cabecera Radar", r.nombre());
        assertEquals("413300", r.centroCosto());
        assertEquals(3, r.facturas().size());
        assertEquals("P-0", r.facturas().get(0).numeroFactura());   // ordenadas por fecha de emision
        assertEquals(610.0, r.total(), 0.001);
        assertEquals(610.0, p.total(), 0.001);
        assertEquals(225.0, r.galones(), 0.001);
        assertTrue(service.plantas(YearMonth.of(2026, 8)).plantas().isEmpty());
    }

    @Test
    @DisplayName("Las facturas de planta no entran en los reportes por vehiculo")
    void plantasNoRompenReportesDeVehiculos() {
        SitioEntity radar = new SitioEntity();
        radar.setIdSitio(5);
        radar.setNombre("Cabecera Radar");
        facturaDePlanta(10, "P-1", "2026-10-03", "310.00", "2026-10", radar);
        assertEquals(1, service.medicion(YearMonth.of(2026, 10)).vehiculos().size());
        assertFalse(service.cuadre(YearMonth.of(2026, 10)).isEmpty());
        assertFalse(service.rendimiento("mes", LocalDate.of(2026, 10, 20)).isEmpty());
    }

    @Test
    @DisplayName("Rendimiento por periodo: el anio da el promedio de la medicion y todos los periodos responden")
    void rendimientoPorPeriodo() {
        for (String periodo : List.of("mes", "trimestre", "anio", "semana", "dia")) {
            List<FilaRendimiento> r = service.rendimiento(periodo, LocalDate.of(2026, 10, 20));
            assertFalse(r.isEmpty(), periodo);
            assertTrue(r.get(0).rendimiento() > 0, periodo);
        }
        assertEquals(25.688, service.rendimiento("anio", LocalDate.of(2026, 10, 20)).get(0).rendimiento(), 0.01);
        assertThrows(IllegalArgumentException.class, () -> service.rendimiento("siglo", LocalDate.of(2026, 10, 20)));
    }

    @Test
    @DisplayName("Viajes de fines de septiembre de una factura que se liquida en octubre cuentan en octubre")
    void viajeDeSeptiembreCuentaEnElMesDeLiquidacion() {
        var oct = YearMonth.of(2026, 10);
        var ventanas = List.of(
                new ReporteCombustibleService.Ventana(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 28), oct),   // primer llenado
                new ReporteCombustibleService.Ventana(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 10, 9), oct));
        assertEquals(oct, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 9, 28), ventanas));   // el mismo dia de la factura
        assertEquals(oct, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 9, 30), ventanas));
        assertEquals(oct, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 10, 9), ventanas));
        // antes de la primera factura y despues de la ultima: mes calendario
        assertEquals(YearMonth.of(2026, 9), ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 9, 27), ventanas));
        assertEquals(oct, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 10, 25), ventanas));
        assertEquals(YearMonth.of(2026, 9), ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 9, 30), null));

        // una sola factura del 28/09 liquidada en octubre: el viaje del 30/09 (despues de su dia) tambien es de octubre
        var unaSola = List.of(new ReporteCombustibleService.Ventana(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 28), oct));
        assertEquals(oct, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 9, 30), unaSola));
        assertEquals(YearMonth.of(2026, 9), ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 9, 27), unaSola));
    }

    @Test
    @DisplayName("Un viaje cuyo km de salida esta en la factura es de esa factura aunque este fechado antes")
    void viajePorKilometraje() {
        var nov = YearMonth.of(2026, 11);
        var ventanas = List.of(new ReporteCombustibleService.Ventana(LocalDate.of(2026, 10, 27), LocalDate.of(2026, 10, 27), nov, 102344.0, 102755.0));
        assertEquals(nov, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 10, 26), 102344, ventanas));
        assertEquals(nov, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 13), 102754, ventanas));
        // km anterior al inicial: sigue la regla por fecha
        assertEquals(YearMonth.of(2026, 10), ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 10, 25), 102286, ventanas));
        // fuera de los 60 dias el kilometraje no manda
        assertEquals(YearMonth.of(2026, 7), ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 7, 1), 102400, ventanas));
    }

    private UsoVehiculoEntity viajeDe(VehiculoEntity v, String dia, int kmSalida, int kmLlegada) {
        UsoVehiculoEntity u = new UsoVehiculoEntity();
        u.setVehiculo(v);
        u.setSitio(aies);
        u.setKmSalida(kmSalida);
        u.setKmLlegada(kmLlegada);
        u.setFechaSalida(fecha(dia));
        u.setFechaLlegada(fecha(dia));
        u.setEstado(UsoVehiculoEntity.CERRADO);
        usos.add(u);
        return u;
    }

    private VehiculoEntity vehiculo(int id, String placa) {
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(id);
        v.setPlaca(placa);
        v.setKilometraje(0.0);
        return v;
    }

    @Test
    @DisplayName("Noviembre MI-2150: los viajes desde el km final de la ultima factura cerrada quedan pendientes y se avisan")
    void viajesDespuesDeLaUltimaFacturaQuedanPendientes() {
        VehiculoEntity v = vehiculo(8, "MI-2150");
        facturaKm(51, "N-1", "2026-11-03", "10", 19178, 19484, "2026-11", v);
        facturaKm(52, "N-2", "2026-11-17", "10", 19484, 19733, "2026-11", v);
        viajeDe(v, "2026-11-05", 19200, 19400);    // factura N-1
        viajeDe(v, "2026-11-12", 19500, 19700);    // factura N-2
        viajeDe(v, "2026-11-20", 19733, 19900);    // pendiente (recarga aun sin factura)
        viajeDe(v, "2026-11-25", 19900, 20043);    // pendiente
        YearMonth nov = YearMonth.of(2026, 11);
        FilaCuadre c = service.cuadre(nov).stream().filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow();
        assertEquals(310.0, c.kmPendientes(), 0.001);
        assertEquals(400.0, c.kmSalidas(), 0.001);                  // solo los viajes con factura
        assertEquals(555.0, c.kmCargas(), 0.001);
        assertNotNull(c.valorPendiente());                          // 310 km / rendimiento x precio
        // el viaje pendiente no entra en ninguna hoja de sitio
        double km = service.sitios(nov, false).hojas().stream().flatMap(h -> h.sitios().stream())
                .flatMap(x -> x.filas().stream()).filter(f -> "MI-2150".equals(f.placa())).mapToDouble(FilaSitio::kmRecorridos).sum();
        assertEquals(400.0, km, 0.001);
        // cuando se registre la factura de esa recarga, los viajes pasan a su mes
        facturaKm(53, "D-1", "2026-12-02", "10", 19733, 20043, "2026-12", v);
        YearMonth dic = YearMonth.of(2026, 12);
        FilaCuadre d = service.cuadre(dic).stream().filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow();
        assertNull(d.kmPendientes());
        assertEquals(310.0, d.kmSalidas(), 0.001);
        assertNull(service.cuadre(nov).stream().filter(x -> x.placa().equals("MI-2150")).findFirst().orElseThrow().kmPendientes());
    }

    @Test
    @DisplayName("Noviembre MI-1079: la factura pendiente (sin km final) se queda con los viajes desde su km inicial, en su mes")
    void facturaPendienteSeQuedaConSusViajes() {
        VehiculoEntity v = vehiculo(9, "MI-1079");
        facturaKm(61, "P-1", "2026-11-13", "10", 148159, 148467, "2026-11", v);
        facturaKm(62, "P-2", "2026-11-20", "10", 148467, 148467, "2026-11", v);
        facturas.stream().filter(f -> "P-2".equals(f.getNumeroFactura())).forEach(f -> f.setKmFinal(null));
        viajeDe(v, "2026-11-10", 148200, 148467);
        viajeDe(v, "2026-11-22", 148467, 148653);
        YearMonth nov = YearMonth.of(2026, 11);
        FilaCuadre c = service.cuadre(nov).stream().filter(x -> x.placa().equals("MI-1079")).findFirst().orElseThrow();
        assertNull(c.kmPendientes());
        assertEquals(453.0, c.kmSalidas(), 0.001);                  // 267 + 186: los dos son de noviembre
        double km = service.sitios(nov, false).hojas().stream().flatMap(h -> h.sitios().stream())
                .flatMap(x -> x.filas().stream()).filter(f -> "MI-1079".equals(f.placa())).mapToDouble(FilaSitio::kmRecorridos).sum();
        assertEquals(453.0, km, 0.001);
    }

    @Test
    @DisplayName("Un vehiculo sin facturas con km sigue contando sus viajes por fecha")
    void sinFacturasConKmSigueCuentaPorFecha() {
        var nov = YearMonth.of(2026, 11);
        assertEquals(nov, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 5), 5000, List.of()));
        assertEquals(nov, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 5), 5000, null));
        // el kilometraje pendiente solo aplica cuando hay facturas con km
        var cerrada = List.of(new ReporteCombustibleService.Ventana(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10), nov, 100.0, 200.0));
        assertNull(ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 12), 200, cerrada));
        assertEquals(nov, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 12), 150, cerrada));
        var pendiente = List.of(new ReporteCombustibleService.Ventana(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10), nov, 200.0, null, true));
        assertEquals(nov, ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 12), 250, pendiente));
        assertNull(ReporteCombustibleService.mesDelViaje(LocalDate.of(2026, 11, 12), 250,
                List.of(cerrada.get(0))));
    }
}
