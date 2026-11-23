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
import Api.Cocesna.ValeControl.Repository.ValeRepository;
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
        when(valeRepo.usadosDelMes(any(), any(), any())).thenReturn(List.<Object[]>of(new Object[]{0L, 0L}));
        service = new LiquidacionService(reportes, ajusteRepo, solicitudRepo, vehiculoRepo, usuarioRepo, valeRepo);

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

    @Test
    @DisplayName("Si no cuadra, sugiere el PRECIO minimo que llega al objetivo, sin pasar de medio centavo")
    void sugierePrecio() {
        Cuadre c = service.cuadre(mes, 490.0);   // faltan $4.00
        assertFalse(c.sugerencias().isEmpty());
        assertTrue(c.sugerencias().size() <= 3);
        for (Sugerencia s : c.sugerencias()) {
            assertEquals(490.0, s.totalNuevo(), 0.006, s.placa());
            assertTrue(Math.abs(s.diferenciaResidual()) < 0.005, s.placa());
            assertTrue(s.precioSugerido() > s.precioActual(), "falta dinero: sube el precio");
        }
        // la primera es la que menos mueve el precio: MI-2150 (valor mas alto, el mismo $4 pesa menos) y cae justo en centavos
        Sugerencia primera = c.sugerencias().get(0);
        assertEquals("MI-2150", primera.placa());
        assertEquals(4.40, primera.precioActual(), 0.0001);
        assertEquals(4.56, primera.precioSugerido(), 0.00001);
        assertEquals(114.0, primera.valorNuevo(), 0.001);
        assertFalse(primera.cambioGrande());
    }

    @Test
    @DisplayName("Si sobra dinero, sugiere bajar el precio")
    void sugiereBajar() {
        Cuadre c = service.cuadre(mes, 480.0);   // sobran $6.00
        assertTrue(c.sugerencias().get(0).precioSugerido() < c.sugerencias().get(0).precioActual());
    }

    @Test
    @DisplayName("Una diferencia enorme se marca como cambio grande")
    void cambioGrande() {
        Cuadre c = service.cuadre(mes, 600.0);   // faltan $114
        assertTrue(c.sugerencias().stream().anyMatch(Sugerencia::cambioGrande));
    }

    @Test
    @DisplayName("El precio sugerido usa 4 decimales cuando los centavos no alcanzan para cuadrar")
    void decimalesSegunNecesidad() {
        // 15 galones por $66.00: para sumar $4 hace falta 4.6667 (4.67 se pasaria 5 centavos)
        Map<String, double[]> v = new LinkedHashMap<>();
        v.put("X-1", new double[]{66.0, 15.0});
        List<Sugerencia> s = LiquidacionService.sugerirPara(v, 4.0, 486.0, Map.of("X-1", 1));
        assertEquals(1, s.size());
        assertEquals(4.6667, s.get(0).precioSugerido(), 0.00001);
        assertTrue(Math.abs(s.get(0).diferenciaResidual()) < 0.005);
        // y se queda en centavos cuando con ellos ya cuadra
        List<Sugerencia> exacto = LiquidacionService.sugerirPara(Map.of("X-1", new double[]{110.0, 25.0}), 4.0, 486.0, Map.of("X-1", 1));
        assertEquals(4.56, exacto.get(0).precioSugerido(), 0.000001);
    }

    @Test
    @DisplayName("Sin galones no se puede sugerir un precio")
    void sinGalones() {
        assertTrue(LiquidacionService.sugerirPara(Map.of("X-1", new double[]{0.0, 0.0}), 4.0, 100.0, Map.of("X-1", 1)).isEmpty());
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
