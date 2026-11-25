package Api.Cocesna.ReporteCombustible;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.ReporteCombustible.DTO.LiquidacionDTO.*;
import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.*;
import Api.Cocesna.ReporteCombustible.Entity.AjusteLiquidacionEntity;
import Api.Cocesna.ReporteCombustible.Repository.AjusteLiquidacionRepository;
import Api.Cocesna.ReporteCombustible.Service.LiquidacionService;
import Api.Cocesna.ReporteCombustible.Service.ReporteCombustibleService;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vale.Repository.SolicitudValeRepository;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.ValeControl.Repository.ValeRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LiquidacionServiceTest {

    private ReporteCombustibleService reportes;
    private AjusteLiquidacionRepository ajusteRepo;
    private SolicitudValeRepository solicitudRepo;
    private VehiculoRepository vehiculoRepo;
    private UsuarioRepository usuarioRepo;
    private ValeRepository valeRepo;
    private FacturaCombustibleRepository facturaRepo;
    private LiquidacionService service;
    private VehiculoEntity mi1510, mi2150;
    private final YearMonth mes = YearMonth.of(2026, 10);

    private static FilaSitio viaje(String placa, double km, double rend, double precio) {
        double gal = km / rend;
        return new FilaSitio(LocalDate.of(2026, 10, 5), placa, km, rend, gal, precio, gal * precio, false, 1000, (int) (1000 + km));
    }

    private static Sitios sitios(List<FilaSitio> filas) {
        double total = filas.stream().mapToDouble(FilaSitio::valor).sum();
        SitioReporte s = new SitioReporte(1, "AIES", "6106000000", "413226", filas, total);
        return new Sitios("2026-10", List.of(new HojaSitios("AIES", List.of(s), total)), List.of(), List.of(), "1330000004", total, List.of());
    }

    @BeforeEach
    void setUp() {
        reportes = mock(ReporteCombustibleService.class);
        ajusteRepo = mock(AjusteLiquidacionRepository.class);
        solicitudRepo = mock(SolicitudValeRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        valeRepo = mock(ValeRepository.class);
        facturaRepo = mock(FacturaCombustibleRepository.class);
        when(facturaRepo.filtrar(any(), any(), any())).thenReturn(List.of());
        when(valeRepo.usadosDelMes(any(), any(), any())).thenReturn(List.<Object[]>of(new Object[]{0L, 0L}));
        service = new LiquidacionService(reportes, ajusteRepo, solicitudRepo, vehiculoRepo, usuarioRepo, valeRepo, facturaRepo);

        mi1510 = new VehiculoEntity();
        mi1510.setIdVehiculo(3);
        mi1510.setPlaca("MI-1510");
        mi2150 = new VehiculoEntity();
        mi2150.setIdVehiculo(4);
        mi2150.setPlaca("MI-2150");
        when(vehiculoRepo.findAll()).thenReturn(List.of(mi1510, mi2150));
        when(vehiculoRepo.findById(3)).thenReturn(Optional.of(mi1510));
        when(usuarioRepo.findByCorreoIgnoreCase(any())).thenReturn(Optional.empty());
        when(ajusteRepo.findByMesOrderByIdAjusteAsc(any())).thenReturn(List.of());
        when(ajusteRepo.save(any(AjusteLiquidacionEntity.class))).thenAnswer(inv -> {
            AjusteLiquidacionEntity a = inv.getArgument(0);
            if (a.getIdAjuste() == null) a.setIdAjuste(77);
            return a;
        });
        // MI-1510: 300 km a 20 km/gal y $4.40 = $66.00 ; MI-2150: 400 km a 16 km/gal y $4.40 = $110.00 ; total vehiculos $176.00
        List<FilaSitio> filas = List.of(viaje("MI-1510", 300, 20, 4.40), viaje("MI-2150", 400, 16, 4.40));
        when(reportes.sitios(eq(mes), anyBoolean())).thenReturn(sitios(filas));
        when(reportes.plantas(mes)).thenReturn(new Plantas("2026-10", List.of(), 310.0));
    }

    @Test
    @DisplayName("Sin objetivo (no hay vales ni valor escrito) no se puede decir si cuadra, pero se muestran los totales")
    void sinObjetivo() {
        when(solicitudRepo.aprobadoEntre(any(), any())).thenReturn(BigDecimal.ZERO);
        Cuadre c = service.cuadre(mes, null);
        assertNull(c.objetivo());
        assertNull(c.diferencia());
        assertFalse(c.cuadra());
        assertEquals(176.0, c.totalVehiculos(), 0.001);
        assertEquals(310.0, c.totalPlantas(), 0.001);
        assertEquals(486.0, c.total(), 0.001);
        assertTrue(c.sugerencias().isEmpty());
        assertEquals(2, c.vehiculos().size());
    }

    @Test
    @DisplayName("El objetivo sale de las solicitudes de vales aprobadas del mes")
    void objetivoDeVales() {
        when(solicitudRepo.aprobadoEntre(any(), any())).thenReturn(new BigDecimal("490.00"));
        Cuadre c = service.cuadre(mes, null);
        assertEquals(490.0, c.objetivo(), 0.001);
        assertEquals("vales", c.objetivoOrigen());
        assertEquals(4.0, c.diferencia(), 0.001);
        assertFalse(c.cuadra());
    }

    @Test
    @DisplayName("Un objetivo escrito a mano manda sobre los vales")
    void objetivoManual() {
        when(solicitudRepo.aprobadoEntre(any(), any())).thenReturn(new BigDecimal("999"));
        Cuadre c = service.cuadre(mes, 486.0);
        assertEquals("manual", c.objetivoOrigen());
        assertTrue(c.cuadra());
        assertTrue(c.sugerencias().isEmpty());
    }

    private static FacturaCombustibleEntity factura(String mesLiq, String total) {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setMesLiquidacion(mesLiq);
        f.setFechaEmision(LocalDate.of(2026, 10, 10));
        f.setTotal(new BigDecimal(total));
        return f;
    }

    @Test
    @DisplayName("Si el mes ya cuadra no se sugiere nada")
    void cuadraNoSugiere() {
        Cuadre c = service.cuadre(mes, 486.0);
        assertTrue(c.cuadra());
        assertTrue(c.sugerencias().isEmpty());
    }

    @Test
    @DisplayName("Muestra dos diferencias: contra los vales y contra el total de las facturas del mes")
    void dosDiferencias() {
        when(facturaRepo.filtrar(any(), any(), any())).thenReturn(List.of(
                factura("2026-10", "300.00"), factura("2026-10", "190.50"), factura("2026-09", "999.00")));
        Cuadre c = service.cuadre(mes, 490.0);
        assertEquals(4.0, c.diferencia(), 0.0001);               // vales 490 - liquidado 486
        assertEquals(490.5, c.totalFacturas(), 0.0001);          // la de septiembre no cuenta
        assertEquals(4.5, c.diferenciaFacturas(), 0.0001);       // facturas 490.50 - liquidado 486
        assertEquals(2, c.cantidadFacturas());
        assertFalse(c.cuadra());
    }

    @Test
    @DisplayName("Solo cuadra cuando las dos diferencias llegan a 0.00")
    void cuadraSoloConAmbas() {
        when(facturaRepo.filtrar(any(), any(), any())).thenReturn(List.of(factura("2026-10", "486.00")));
        assertTrue(service.cuadre(mes, 486.0).cuadra());
        when(facturaRepo.filtrar(any(), any(), any())).thenReturn(List.of(factura("2026-10", "487.00")));
        Cuadre c = service.cuadre(mes, 486.0);
        assertFalse(c.cuadra());
        assertEquals(1.0, c.diferenciaFacturas(), 0.0001);
        // los vales ya cuadran: lo que falta mover es lo de las facturas
        assertFalse(c.sugerencias().isEmpty());
    }

    @Test
    @DisplayName("Sin vales aprobados ni valor escrito, el objetivo son los vales usados en las facturas")
    void objetivoDeValesUsados() {
        when(solicitudRepo.aprobadoEntre(any(), any())).thenReturn(BigDecimal.ZERO);
        when(valeRepo.usadosDelMes(eq("2026-10"), any(), any())).thenReturn(List.<Object[]>of(new Object[]{3L, 490L}));
        Cuadre c = service.cuadre(mes, null);
        assertEquals("valesUsados", c.objetivoOrigen());
        assertEquals(490.0, c.objetivo(), 0.001);
        assertEquals(4.0, c.diferencia(), 0.001);
    }

    @Test
    @DisplayName("Primero reparte entre vehiculos; la alternativa de uno solo puede ser el precio en centavos")
    void sugierePrecioEnCentavos() {
        Cuadre c = service.cuadre(mes, 490.0);   // faltan $4.00: solo MI-2150 a $4.56 cuadra al centavo
        assertEquals(2, c.sugerencias().get(0).cambios().size(), "primero la repartida");
        Sugerencia s = c.sugerencias().stream().filter(o -> o.cambios().size() == 1).findFirst().orElseThrow();
        CambioSugerido x = s.cambios().get(0);
        assertEquals("MI-2150", x.placa());
        assertEquals("PRECIO", x.tipo());
        assertEquals(4.56, x.sugerido(), 0.00001);
        assertEquals(490.0, s.totalNuevo(), 0.006);
        assertTrue(Math.abs(s.diferenciaResidual()) < 0.005);
    }

    @Test
    @DisplayName("Propone rendimientos con 2 decimales y deja primero el cambio relativo mas pequeno")
    void sugiereRendimientoEnDosDecimales() {
        Cuadre c = service.cuadre(mes, 489.47);
        assertFalse(c.sugerencias().isEmpty());
        assertTrue(c.sugerencias().size() <= 3);
        Sugerencia primera = c.sugerencias().get(0);
        assertEquals(2, primera.cambios().size(), "primero la repartida entre dos");
        CambioSugerido solo = c.sugerencias().stream().filter(o -> o.cambios().size() == 1).findFirst().orElseThrow().cambios().get(0);
        assertEquals("MI-1510", solo.placa());
        assertEquals("RENDIMIENTO", solo.tipo());
        assertEquals(19.00, solo.sugerido(), 0.00001);
        for (Sugerencia s : c.sugerencias()) {
            assertTrue(Math.abs(s.diferenciaResidual()) < 0.005);
            assertEquals(489.47, s.totalNuevo(), 0.006);
        }
        double anterior = 0;
        for (Sugerencia s : c.sugerencias()) {
            double m = s.cambios().stream().mapToDouble(x -> Math.abs(x.cambioPorcentaje())).max().orElse(0);
            assertTrue(m >= anterior);
            anterior = m;
        }
    }

    @Test
    @DisplayName("Si sobra dinero, sugiere subir el rendimiento")
    void sugiereSubir() {
        Cuadre c = service.cuadre(mes, 483.0);   // sobran $3.00
        CambioSugerido x = c.sugerencias().get(0).cambios().get(0);
        if ("RENDIMIENTO".equals(x.tipo())) assertTrue(x.sugerido() > x.actual());
        assertTrue(x.valorNuevo() < x.valorActual());
    }

    @Test
    @DisplayName("Una diferencia enorme se marca como cambio grande")
    void cambioGrande() {
        Cuadre c = service.cuadre(mes, 600.0);   // faltan $114
        assertTrue(c.sugerencias().stream().anyMatch(Sugerencia::cambioGrande));
    }

    @Test
    @DisplayName("Un solo vehiculo en el mes: la sugerencia lo mueve solo a el")
    void unSoloVehiculo() {
        when(reportes.sitios(eq(mes), anyBoolean())).thenReturn(sitios(List.of(viaje("MI-1510", 300, 20, 4.40))));
        when(reportes.plantas(mes)).thenReturn(new Plantas("2026-10", List.of(), 0.0));
        Cuadre c = service.cuadre(mes, 68.1);   // vale $66.00: faltan $2.10
        assertFalse(c.sugerencias().isEmpty());
        for (Sugerencia s : c.sugerencias()) {
            assertEquals(1, s.cambios().size());
            assertEquals("MI-1510", s.cambios().get(0).placa());
            assertTrue(Math.abs(s.diferenciaResidual()) < 0.005);
        }
    }

    @Test
    @DisplayName("Con una diferencia de pocos centavos se cierra moviendo como mucho dos vehiculos")
    void dosVehiculos() {
        // Dos vehiculos "gruesos": con 2 decimales de rendimiento y centavos de precio ninguno llega solo
        LiquidacionService.Veh a = new LiquidacionService.Veh(1, "A-1", 66.0, 528.0, 120, 8);
        LiquidacionService.Veh b = new LiquidacionService.Veh(2, "B-2", 60.0, 660.0, 150, 11);
        List<Sugerencia> r = LiquidacionService.sugerirPara(List.of(a, b), 0.03, 126.0);
        assertFalse(r.isEmpty());
        for (Sugerencia s : r) {
            assertTrue(s.cambios().size() <= 2);
            assertTrue(Math.abs(s.diferenciaResidual()) < 0.005);
            assertEquals(126.03, s.totalNuevo(), 0.006);
        }
    }

    @Test
    @DisplayName("Con varios vehiculos reparte entre tres, con cambios mas pequenos que moviendo uno solo (nunca todos)")
    void reparteEntreTres() {
        double precio = 4.423889;
        double[][] datos = {{418, 33.6216}, {398, 44.0178}, {856, 25.6881}, {317, 23.4467}, {1181, 52.2462}, {642, 27.8073}};
        List<LiquidacionService.Veh> vs = new java.util.ArrayList<>();
        double total = 310;
        for (int i = 0; i < datos.length; i++) {
            double a = datos[i][0] * precio, valor = a / datos[i][1];
            total += valor;
            vs.add(new LiquidacionService.Veh(i + 1, "V-" + i, valor, a, datos[i][0], datos[i][1]));
        }
        List<Sugerencia> r = LiquidacionService.sugerirPara(vs, 820 - total, total);

        Sugerencia primera = r.get(0);
        assertEquals(3, primera.cambios().size());
        assertTrue(primera.cambios().stream().allMatch(x -> Math.abs(x.cambioPorcentaje()) < 2), "cambios muy pequenos");
        assertEquals(820.0, primera.totalNuevo(), 0.006);
        for (Sugerencia s : r) {
            assertTrue(s.cambios().size() < vs.size());
            assertTrue(Math.abs(s.diferenciaResidual()) < 0.005);
        }
    }

    @Test
    @DisplayName("Una diferencia de fracciones de centavo tambien se cierra con un solo vehiculo")
    void decimalesSegunNecesidad() {
        LiquidacionService.Veh x = new LiquidacionService.Veh(1, "X-1", 5.0, 100.0, 22.0, 20.0);
        List<Sugerencia> s = LiquidacionService.sugerirPara(List.of(x), 0.0123, 5.0);
        assertFalse(s.isEmpty());
        assertTrue(s.size() <= 3);
        assertTrue(Math.abs(s.get(0).diferenciaResidual()) < 0.005);
    }

    @Test
    @DisplayName("Los vales usados del mes (cupones ligados a facturas) se comparan con el total liquidado")
    void valesUsados() {
        when(valeRepo.usadosDelMes(eq("2026-10"), any(), any())).thenReturn(List.<Object[]>of(new Object[]{3L, 490L}));
        Cuadre c = service.cuadre(mes, null);
        assertEquals(490.0, c.valesUsados(), 0.001);
        assertEquals(3, c.cantidadValesUsados());
        assertEquals(4.0, c.diferenciaVales(), 0.001);   // 490 - 486
    }

    @Test
    @DisplayName("Sin vales usados el valor es 0.00")
    void sinValesUsados() {
        when(valeRepo.usadosDelMes(any(), any(), any())).thenReturn(List.of());
        Cuadre c = service.cuadre(mes, null);
        assertEquals(0.0, c.valesUsados(), 0.0);
        assertEquals(0, c.cantidadValesUsados());
    }

    @Test
    @DisplayName("Un ajuste de precio deja el rendimiento igual y muestra el precio real y el ajustado")
    void precioAjustado() {
        AjusteLiquidacionEntity a = new AjusteLiquidacionEntity();
        a.setIdAjuste(11);
        a.setMes("2026-10");
        a.setVehiculo(mi1510);
        a.setPrecio(new BigDecimal("4.5000"));
        a.setMotivo("Cuadrar con los vales del mes");
        when(ajusteRepo.findByMesOrderByIdAjusteAsc("2026-10")).thenReturn(List.of(a));
        // con el precio ajustado MI-1510: 300/20 x 4.50 = 67.50
        List<FilaSitio> ajustadas = List.of(viaje("MI-1510", 300, 20, 4.50), viaje("MI-2150", 400, 16, 4.40));
        when(reportes.sitios(mes, true)).thenReturn(sitios(ajustadas));
        Cuadre c = service.cuadre(mes, 487.5);
        FilaVehiculo f = c.vehiculos().stream().filter(x -> x.placa().equals("MI-1510")).findFirst().orElseThrow();
        assertTrue(f.ajustado());
        assertEquals(20.0, f.rendimientoBase(), 0.0001);
        assertEquals(20.0, f.rendimiento(), 0.0001);
        assertEquals(4.40, f.precioBase(), 0.0001);
        assertEquals(4.50, f.precio(), 0.0001);
        assertEquals(66.0, f.valorBase(), 0.01);
        assertEquals(67.5, f.valor(), 0.01);
        assertEquals(487.5, c.total(), 0.001);
        assertTrue(c.cuadra());
    }

    @Test
    @DisplayName("Un ajuste solo de precio se guarda sin rendimiento")
    void guardaSoloPrecio() {
        AjusteDTO d = new AjusteDTO();
        d.setMes("2026-10");
        d.setIdVehiculo(3);
        d.setPrecio(new BigDecimal("4.5"));
        d.setMotivo("Cuadrar con los vales del mes");
        AjusteVista v = service.guardarAjuste(d, "x@x.com");
        assertNull(v.rendimiento());
        assertEquals(4.5, v.precio(), 0.00001);
    }

    // ------------------------------------------------------------------ ajustes

    @Test
    @DisplayName("Guarda un ajuste con motivo; si ya existia para el vehiculo y mes, lo reemplaza")
    void guardaAjuste() {
        AjusteDTO d = new AjusteDTO();
        d.setMes("2026-10");
        d.setIdVehiculo(3);
        d.setRendimiento(new BigDecimal("19.8765"));
        d.setMotivo("Cuadrar con los vales del mes");
        AjusteVista v = service.guardarAjuste(d, "x@x.com");
        assertEquals(19.8765, v.rendimiento(), 0.00001);
        assertEquals("MI-1510", v.placa());
        assertEquals("Cuadrar con los vales del mes", v.motivo());

        AjusteLiquidacionEntity previo = new AjusteLiquidacionEntity();
        previo.setIdAjuste(5);
        previo.setVehiculo(mi1510);
        when(ajusteRepo.findByMesAndVehiculo_IdVehiculo("2026-10", 3)).thenReturn(Optional.of(previo));
        d.setRendimiento(new BigDecimal("20.5"));
        assertEquals(5, service.guardarAjuste(d, "x@x.com").idAjuste());
    }

    @Test
    @DisplayName("El ajuste exige rendimiento o precio, y un vehiculo que exista")
    void validaAjuste() {
        AjusteDTO sinNada = new AjusteDTO();
        sinNada.setMes("2026-10");
        sinNada.setIdVehiculo(3);
        sinNada.setMotivo("Cuadre del mes");
        assertThrows(IllegalArgumentException.class, () -> service.guardarAjuste(sinNada, "x@x.com"));

        AjusteDTO otro = new AjusteDTO();
        otro.setMes("2026-10");
        otro.setIdVehiculo(99);
        otro.setPrecio(new BigDecimal("4.4"));
        otro.setMotivo("Cuadre del mes");
        when(vehiculoRepo.findById(99)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.guardarAjuste(otro, "x@x.com"));
    }

    @Test
    @DisplayName("No se ajusta un mes futuro")
    void noMesFuturo() {
        AjusteDTO d = new AjusteDTO();
        d.setMes(YearMonth.now().plusMonths(2).toString());
        d.setIdVehiculo(3);
        d.setPrecio(new BigDecimal("4.4"));
        d.setMotivo("Cuadre del mes");
        assertThrows(IllegalArgumentException.class, () -> service.guardarAjuste(d, "x@x.com"));
    }

    @Test
    @DisplayName("Los vehiculos con ajuste aparecen marcados y con su valor base")
    void marcaAjustados() {
        AjusteLiquidacionEntity a = new AjusteLiquidacionEntity();
        a.setIdAjuste(9);
        a.setMes("2026-10");
        a.setVehiculo(mi1510);
        a.setRendimiento(new BigDecimal("19.0000"));
        a.setMotivo("Cuadre del mes");
        when(ajusteRepo.findByMesOrderByIdAjusteAsc("2026-10")).thenReturn(List.of(a));
        // con ajuste, MI-1510 rinde 19: 300/19 x 4.40 = 69.4737
        List<FilaSitio> ajustadas = List.of(viaje("MI-1510", 300, 19, 4.40), viaje("MI-2150", 400, 16, 4.40));
        when(reportes.sitios(mes, true)).thenReturn(sitios(ajustadas));
        Cuadre c = service.cuadre(mes, 490.0);
        FilaVehiculo f = c.vehiculos().stream().filter(x -> x.placa().equals("MI-1510")).findFirst().orElseThrow();
        assertTrue(f.ajustado());
        assertEquals(9, f.idAjuste());
        assertEquals(20.0, f.rendimientoBase(), 0.001);
        assertEquals(19.0, f.rendimiento(), 0.001);
        assertEquals(66.0, f.valorBase(), 0.01);
        assertEquals(69.4737, f.valor(), 0.001);
        assertEquals(1, c.ajustes().size());
    }

    @Test
    @DisplayName("Eliminar un ajuste que no existe da error")
    void eliminaInexistente() {
        when(ajusteRepo.findById(1)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.eliminarAjuste(1));
    }
}
