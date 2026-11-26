package Api.Cocesna.Factura;

import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.DTO.FacturaCombustibleDTO;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Factura.Service.FacturaCombustibleService;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.ValeControl.Service.ValeControlService;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FacturaCombustibleServiceTest {

    private FacturaCombustibleRepository repo;
    private VehiculoRepository vehiculoRepo;
    private UsuarioRepository usuarioRepo;
    private CombustibleRepository combustibleRepo;
    private SitioRepository sitioRepo;
    private ValeControlService vales;
    private FacturaCombustibleService service;

    @BeforeEach
    void setUp() {
        repo = mock(FacturaCombustibleRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        combustibleRepo = mock(CombustibleRepository.class);
        sitioRepo = mock(SitioRepository.class);
        vales = mock(ValeControlService.class);
        service = new FacturaCombustibleService(repo, vehiculoRepo, usuarioRepo, combustibleRepo, sitioRepo, vales);

        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(7);
        v.setPlaca("MI-2150");
        when(vehiculoRepo.findById(7)).thenReturn(Optional.of(v));
        when(usuarioRepo.findByCorreoIgnoreCase(any())).thenReturn(Optional.empty());
        when(repo.save(any(FacturaCombustibleEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(combustibleRepo.sumaCargasEntre(anyInt(), any(), any())).thenReturn(55.0);
    }

    /** Factura real 18154: 12.4325 gal x 4.1239 + Fovial 2.4865 + Cotrans 1.2433 = 55.00. */
    private FacturaCombustibleDTO factura18154() {
        FacturaCombustibleDTO d = new FacturaCombustibleDTO();
        d.setNumeroFactura("18154");
        d.setFechaEmision(LocalDate.of(2026, 9, 28));
        d.setIdVehiculo(7);
        d.setTipoCombustible("Diesel");
        d.setGalones(new BigDecimal("12.4325"));
        d.setPrecioGalon(new BigDecimal("4.1239"));
        d.setFovial(new BigDecimal("2.4865"));
        d.setCotrans(new BigDecimal("1.2433"));
        d.setTotal(new BigDecimal("55.00"));
        d.setCupones("AC10042 al AC10043");
        return d;
    }

    @Test
    @DisplayName("La factura real 18154 se registra y cuadra con las cargas de $55")
    void registraFacturaReal() {
        FacturaCombustibleDTO guardada = service.crear(factura18154(), "asistente@cocesna.org");
        assertEquals("18154", guardada.getNumeroFactura());
        assertEquals("MI-2150", guardada.getPlaca());
        assertEquals(new BigDecimal("55.00"), guardada.getTotal());
        assertEquals(new BigDecimal("55.00"), guardada.getSumaCargas());
        assertTrue(guardada.getCoincideConCargas());
    }

    @Test
    @DisplayName("Si las cargas no suman el total, lo indica con la diferencia")
    void avisaDiferenciaConCargas() {
        when(combustibleRepo.sumaCargasEntre(anyInt(), any(), any())).thenReturn(45.0);
        FacturaCombustibleDTO guardada = service.crear(factura18154(), "x@x.com");
        assertFalse(guardada.getCoincideConCargas());
        assertEquals(new BigDecimal("10.00"), guardada.getDiferenciaCargas());
    }

    @Test
    @DisplayName("Rechaza una factura cuyo total no cuadra con galones, precio, Fovial y Cotrans")
    void rechazaTotalQueNoCuadra() {
        FacturaCombustibleDTO d = factura18154();
        d.setTotal(new BigDecimal("60.00"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.crear(d, "x@x.com"));
        assertTrue(e.getMessage().contains("no concuerda"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Acepta redondeos de hasta cinco centavos")
    void aceptaRedondeoPequeno() {
        FacturaCombustibleDTO d = factura18154();
        d.setTotal(new BigDecimal("55.03"));
        assertDoesNotThrow(() -> service.crear(d, "x@x.com"));
    }

    @Test
    @DisplayName("No permite repetir el numero de factura")
    void rechazaNumeroRepetido() {
        when(repo.existsByNumeroFacturaIgnoreCase("18154")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.crear(factura18154(), "x@x.com"));
    }

    @Test
    @DisplayName("No permite una fecha futura")
    void rechazaFechaFutura() {
        FacturaCombustibleDTO d = factura18154();
        d.setFechaEmision(LocalDate.now().plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> service.crear(d, "x@x.com"));
    }

    @Test
    @DisplayName("La placa debe existir")
    void rechazaPlacaInexistente() {
        FacturaCombustibleDTO d = factura18154();
        d.setIdVehiculo(99);
        when(vehiculoRepo.findById(99)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.crear(d, "x@x.com"));
    }

    // ------------------------------------------------------------------ Fase 1: km, mes de liquidacion y facturas de planta

    @Test
    @DisplayName("Guarda el km inicial y final y calcula los km recorridos")
    void guardaKilometraje() {
        FacturaCombustibleDTO d = factura18154();
        d.setKmInicial(98500.0);
        d.setKmFinal(98812.5);
        FacturaCombustibleDTO guardada = service.crear(d, "x@x.com");
        assertEquals(98500.0, guardada.getKmInicial());
        assertEquals(98812.5, guardada.getKmFinal());
        assertEquals(312.5, guardada.getKmRecorridos());
    }

    @Test
    @DisplayName("El km final no puede ser menor que el inicial")
    void rechazaKmFinalMenor() {
        FacturaCombustibleDTO d = factura18154();
        d.setKmInicial(100.0);
        d.setKmFinal(90.0);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.crear(d, "x@x.com"));
        assertTrue(e.getMessage().contains("km final"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("El km final solo va con el inicial; el inicial puede ir solo")
    void rechazaKmFinalSinInicial() {
        FacturaCombustibleDTO e = factura18154();
        e.setKmFinal(100.0);
        assertThrows(IllegalArgumentException.class, () -> service.crear(e, "x@x.com"));
        FacturaCombustibleDTO d = factura18154();
        d.setKmInicial(100.0);
        FacturaCombustibleDTO guardada = service.crear(d, "x@x.com");
        assertEquals(100.0, guardada.getKmInicial());
        assertNull(guardada.getKmFinal());
        assertNull(guardada.getKmRecorridos());
    }

    private FacturaCombustibleEntity facturaConKm(int id, String dia, Double ini, Double fin) {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(id);
        f.setNumeroFactura("F" + id);
        f.setFechaEmision(LocalDate.parse(dia));
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(7);
        v.setPlaca("MI-2150");
        f.setVehiculo(v);
        f.setKmInicial(ini);
        f.setKmFinal(fin);
        f.setGalones(new BigDecimal("1"));
        f.setTotal(new BigDecimal("1"));
        return f;
    }

    @Test
    @DisplayName("Al registrar la siguiente factura, el km final de la anterior se completa con el km inicial de la nueva")
    void completaKmFinalDeLaAnterior() {
        FacturaCombustibleEntity anterior = facturaConKm(1, "2026-09-29", 101946.0, null);
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(anterior));
        FacturaCombustibleDTO nueva = factura18154();
        nueva.setFechaEmision(LocalDate.of(2026, 10, 27));
        nueva.setKmInicial(102344.0);
        service.crear(nueva, "x@x.com");
        assertEquals(102344.0, anterior.getKmFinal());
        verify(repo).save(anterior);
    }

    @Test
    @DisplayName("No se pisa un km final escrito a mano, ni se completa con un km menor")
    void noPisaKmFinal() {
        FacturaCombustibleEntity conFinal = facturaConKm(1, "2026-09-29", 101946.0, 102000.0);
        FacturaCombustibleEntity mayor = facturaConKm(2, "2026-09-30", 200000.0, null);   // km inicial mayor que el de la nueva
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(conFinal));
        FacturaCombustibleDTO nueva = factura18154();
        nueva.setFechaEmision(LocalDate.of(2026, 10, 27));
        nueva.setKmInicial(102344.0);
        service.crear(nueva, "x@x.com");
        assertEquals(102000.0, conFinal.getKmFinal());
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(mayor));
        service.crear(nueva, "x@x.com");
        assertNull(mayor.getKmFinal());
    }

    @Test
    @DisplayName("Una factura anterior registrada despues toma su km final de la siguiente que ya existe")
    void tomaKmFinalDeLaSiguiente() {
        FacturaCombustibleEntity siguiente = facturaConKm(9, "2026-10-27", 102344.0, null);
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(siguiente));
        FacturaCombustibleDTO anterior = factura18154();   // 28/09
        anterior.setKmInicial(101946.0);
        FacturaCombustibleDTO guardada = service.crear(anterior, "x@x.com");
        assertEquals(102344.0, guardada.getKmFinal());
        assertEquals(398.0, guardada.getKmRecorridos());
    }

    @Test
    @DisplayName("Los cupones se guardan si se entienden y dan error si no")
    void validaCupones() {
        FacturaCombustibleDTO d = factura18154();
        d.setCupones("DEL # AB 25 AL AB 29");
        assertEquals("DEL # AB 25 AL AB 29", service.crear(d, "x@x.com").getCupones());
        FacturaCombustibleDTO malo = factura18154();
        malo.setCupones("DEL");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.crear(malo, "x@x.com"));
        assertTrue(e.getMessage().startsWith("Cupones"));
    }

    private FacturaCombustibleDTO dtoDe(FacturaCombustibleEntity f) {
        FacturaCombustibleDTO d = factura18154();
        d.setNumeroFactura(f.getNumeroFactura());
        d.setFechaEmision(f.getFechaEmision());
        d.setKmInicial(f.getKmInicial());
        d.setKmFinal(f.getKmFinal());
        d.setCupones(null);
        return d;
    }

    @Test
    @DisplayName("El km final completado por el sistema queda marcado como automatico")
    void kmFinalAutomaticoQuedaMarcado() {
        FacturaCombustibleEntity anterior = facturaConKm(1, "2026-09-29", 101946.0, null);
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(anterior));
        FacturaCombustibleDTO nueva = factura18154();
        nueva.setFechaEmision(LocalDate.of(2026, 10, 27));
        nueva.setKmInicial(102344.0);
        service.crear(nueva, "x@x.com");
        assertEquals(1, anterior.getKmFinalAuto());
        assertEquals(102344.0, anterior.getKmFinal());
    }

    @Test
    @DisplayName("Al corregir el km inicial de la siguiente factura, el km final automatico de la anterior cambia solo")
    void corregirKmInicialActualizaElAutomatico() {
        FacturaCombustibleEntity anterior = facturaConKm(1, "2026-09-29", 101946.0, 102344.0);
        anterior.setKmFinalAuto(1);
        FacturaCombustibleEntity siguiente = facturaConKm(2, "2026-10-27", 102344.0, null);
        siguiente.setCupones(null);
        when(repo.findById(2)).thenReturn(Optional.of(siguiente));
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(anterior, siguiente));
        FacturaCombustibleDTO cambio = dtoDe(siguiente);
        cambio.setKmInicial(102400.0);   // se corrige el km inicial
        service.actualizar(2, cambio);
        assertEquals(102400.0, anterior.getKmFinal());
        assertEquals(1, anterior.getKmFinalAuto());
    }

    @Test
    @DisplayName("Un km final escrito a mano no cambia al corregir la siguiente factura; la lista avisa que no coincide")
    void kmFinalAManoNoCambiaPeroSeAvisa() {
        FacturaCombustibleEntity anterior = facturaConKm(1, "2026-09-29", 101946.0, 102300.0);   // a mano (auto = 0)
        FacturaCombustibleEntity siguiente = facturaConKm(2, "2026-10-27", 102344.0, null);
        when(repo.findById(2)).thenReturn(Optional.of(siguiente));
        when(repo.filtrar(any(), any(), any())).thenReturn(List.of(siguiente, anterior));
        FacturaCombustibleDTO cambio = dtoDe(siguiente);
        cambio.setKmInicial(102400.0);
        service.actualizar(2, cambio);
        assertEquals(102300.0, anterior.getKmFinal());
        assertEquals(0, anterior.getKmFinalAuto());
        siguiente.setKmInicial(102400.0);
        List<FacturaCombustibleDTO> lista = service.listar(null, null, null);
        FacturaCombustibleDTO ant = lista.stream().filter(x -> "F1".equals(x.getNumeroFactura())).findFirst().orElseThrow();
        assertEquals(102400.0, ant.getKmSiguiente());
        assertFalse(ant.getKmFinalAuto());
    }

    @Test
    @DisplayName("Al editar una factura con km final automatico y devolverlo igual, sigue siendo automatico; si lo cambia, pasa a mano")
    void editarConservaOCambiaLaMarca() {
        FacturaCombustibleEntity f = facturaConKm(1, "2026-09-29", 101946.0, 102344.0);
        f.setKmFinalAuto(1);
        FacturaCombustibleEntity sig = facturaConKm(2, "2026-10-27", 102344.0, null);
        when(repo.findById(1)).thenReturn(Optional.of(f));
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(f, sig));
        service.actualizar(1, dtoDe(f));
        assertEquals(1, f.getKmFinalAuto());
        FacturaCombustibleDTO manual = dtoDe(f);
        manual.setKmFinal(102350.0);
        service.actualizar(1, manual);
        assertEquals(0, f.getKmFinalAuto());
        assertEquals(102350.0, f.getKmFinal());
    }

    @Test
    @DisplayName("Al borrar la factura siguiente, el km final automatico de la anterior vuelve a quedar pendiente")
    void borrarSiguienteDejaPendienteElAutomatico() {
        FacturaCombustibleEntity anterior = facturaConKm(1, "2026-09-29", 101946.0, 102344.0);
        anterior.setKmFinalAuto(1);
        FacturaCombustibleEntity siguiente = facturaConKm(2, "2026-10-27", 102344.0, null);
        when(repo.findById(2)).thenReturn(Optional.of(siguiente));
        when(repo.filtrar(eq(7), any(), any())).thenReturn(List.of(anterior));   // ya sin la borrada
        service.eliminar(2);
        assertNull(anterior.getKmFinal());
        assertEquals(0, anterior.getKmFinalAuto());
    }

    @Test
    @DisplayName("Sin ninguna carga registrada, la factura lo dice en vez de marcar una diferencia")
    void sinCargas() {
        when(combustibleRepo.sumaCargasEntre(anyInt(), any(), any())).thenReturn(0.0);
        FacturaCombustibleDTO guardada = service.crear(factura18154(), "x@x.com");
        assertTrue(guardada.getSinCargas());
        assertFalse(guardada.getCoincideConCargas());
        when(combustibleRepo.sumaCargasEntre(anyInt(), any(), any())).thenReturn(45.0);
        assertFalse(service.crear(factura18154(), "x@x.com").getSinCargas());
    }

    @Test
    @DisplayName("Sin km la factura se guarda igual (facturas anteriores o sin dato)")
    void kmEsOpcional() {
        FacturaCombustibleDTO guardada = service.crear(factura18154(), "x@x.com");
        assertNull(guardada.getKmInicial());
        assertNull(guardada.getKmRecorridos());
    }

    @Test
    @DisplayName("El tipo de combustible es opcional")
    void tipoCombustibleOpcional() {
        FacturaCombustibleDTO d = factura18154();
        d.setTipoCombustible("  ");
        assertNull(service.crear(d, "x@x.com").getTipoCombustible());
    }

    @Test
    @DisplayName("Sin mes de liquidacion, se liquida en el mes de emision")
    void mesPorDefecto() {
        assertEquals("2026-09", service.crear(factura18154(), "x@x.com").getMesLiquidacion());
    }

    @Test
    @DisplayName("Una factura anterior puede liquidarse en un mes posterior")
    void liquidaEnMesPosterior() {
        FacturaCombustibleDTO d = factura18154();
        d.setMesLiquidacion("2026-10");
        assertEquals("2026-10", service.crear(d, "x@x.com").getMesLiquidacion());
    }

    @Test
    @DisplayName("El mes de liquidacion no puede ser anterior a la emision ni futuro")
    void rechazaMesInvalido() {
        FacturaCombustibleDTO antes = factura18154();
        antes.setMesLiquidacion("2026-08");
        assertThrows(IllegalArgumentException.class, () -> service.crear(antes, "x@x.com"));

        FacturaCombustibleDTO futuro = factura18154();
        futuro.setMesLiquidacion(java.time.YearMonth.now().plusMonths(1).toString());
        assertThrows(IllegalArgumentException.class, () -> service.crear(futuro, "x@x.com"));
    }

    @Test
    @DisplayName("Una factura de planta lleva sitio, sin placa ni kilometraje")
    void facturaDePlanta() {
        SitioEntity radar = new SitioEntity();
        radar.setIdSitio(3);
        radar.setNombre("Cabecera Radar");
        when(sitioRepo.findById(3)).thenReturn(Optional.of(radar));
        FacturaCombustibleDTO d = factura18154();
        d.setIdVehiculo(null);
        d.setIdSitio(3);
        FacturaCombustibleDTO guardada = service.crear(d, "x@x.com");
        assertEquals(3, guardada.getIdSitio());
        assertEquals("Cabecera Radar", guardada.getNombreSitio());
        assertNull(guardada.getIdVehiculo());
        assertNull(guardada.getCoincideConCargas());
    }

    @Test
    @DisplayName("Debe elegirse placa o sitio, pero no ambos ni ninguno")
    void placaOSitio() {
        FacturaCombustibleDTO ninguno = factura18154();
        ninguno.setIdVehiculo(null);
        assertThrows(IllegalArgumentException.class, () -> service.crear(ninguno, "x@x.com"));

        FacturaCombustibleDTO ambos = factura18154();
        ambos.setIdSitio(3);
        assertThrows(IllegalArgumentException.class, () -> service.crear(ambos, "x@x.com"));
    }

    @Test
    @DisplayName("Una factura de sitio no admite kilometraje")
    void sitioSinKm() {
        SitioEntity radar = new SitioEntity();
        radar.setIdSitio(3);
        when(sitioRepo.findById(3)).thenReturn(Optional.of(radar));
        FacturaCombustibleDTO d = factura18154();
        d.setIdVehiculo(null);
        d.setIdSitio(3);
        d.setKmInicial(1.0);
        d.setKmFinal(2.0);
        assertThrows(IllegalArgumentException.class, () -> service.crear(d, "x@x.com"));
    }

    @Test
    @DisplayName("Los cupones de la factura se ligan al inventario de vales")
    void ligaValesDeLosCupones() {
        service.crear(factura18154(), "x@x.com");
        verify(vales).sincronizarConFactura(any(FacturaCombustibleEntity.class));
    }

    @Test
    @DisplayName("Sin cupones no se toca el inventario de vales")
    void sinCuponesNoConsultaVales() {
        FacturaCombustibleDTO d = factura18154();
        d.setCupones(null);
        service.crear(d, "x@x.com");
        verify(vales, never()).sincronizarConFactura(any());
    }

    @Test
    @DisplayName("Un fallo en el inventario de vales no impide guardar la factura")
    void falloDeValesNoBloquea() {
        when(vales.sincronizarConFactura(any())).thenThrow(new RuntimeException("tabla no existe"));
        assertDoesNotThrow(() -> service.crear(factura18154(), "x@x.com"));
        verify(repo).save(any(FacturaCombustibleEntity.class));
    }

    @Test
    @DisplayName("Al eliminar una factura se liberan sus vales")
    void liberaValesAlEliminar() {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(5);
        when(repo.findById(5)).thenReturn(Optional.of(f));
        service.eliminar(5);
        verify(vales).liberarDeFactura(5);
        verify(repo).delete(f);
    }

    @Test
    @DisplayName("Sugiere como km inicial el km final de la ultima factura de la placa (o avisa que aun no lo tiene)")
    void ultimoKm() {
        FacturaCombustibleEntity anterior = new FacturaCombustibleEntity();
        anterior.setKmInicial(98500.0);
        anterior.setKmFinal(98812.5);
        anterior.setNumeroFactura("18100");
        anterior.setFechaEmision(LocalDate.of(2026, 9, 20));
        when(repo.findFirstByVehiculo_IdVehiculoAndKmInicialIsNotNullOrderByFechaEmisionDescIdFacturaDesc(7)).thenReturn(Optional.of(anterior));
        assertEquals(98812.5, service.ultimoKm(7).getKmFinal());
        anterior.setKmFinal(null);
        assertNull(service.ultimoKm(7).getKmFinal());
        assertEquals(98500.0, service.ultimoKm(7).getKmInicial());
        assertNull(service.ultimoKm(8));
    }

    @Test
    @DisplayName("Al editar se puede conservar el mismo numero, pero no tomar el de otra factura")
    void editarValidaNumero() {
        FacturaCombustibleEntity existente = new FacturaCombustibleEntity();
        existente.setIdFactura(1);
        existente.setVehiculo(vehiculoRepo.findById(7).get());
        existente.setFechaEmision(LocalDate.of(2026, 9, 28));
        existente.setTotal(new BigDecimal("55.00"));
        when(repo.findById(1)).thenReturn(Optional.of(existente));
        when(repo.findByNumeroFacturaIgnoreCase("18154")).thenReturn(Optional.of(existente));
        assertDoesNotThrow(() -> service.actualizar(1, factura18154()));

        FacturaCombustibleEntity otra = new FacturaCombustibleEntity();
        otra.setIdFactura(2);
        when(repo.findByNumeroFacturaIgnoreCase("18154")).thenReturn(Optional.of(otra));
        assertThrows(IllegalArgumentException.class, () -> service.actualizar(1, factura18154()));
    }
}
