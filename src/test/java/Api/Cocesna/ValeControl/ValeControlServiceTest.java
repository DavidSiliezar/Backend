package Api.Cocesna.ValeControl;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.ValeControl.DTO.CambioEstadoValeDTO;
import Api.Cocesna.ValeControl.DTO.CompraValesDTO;
import Api.Cocesna.ValeControl.DTO.IngresoValesDTO;
import Api.Cocesna.ValeControl.DTO.InventarioValesDTO;
import Api.Cocesna.ValeControl.DTO.ValeDTO;
import Api.Cocesna.ValeControl.Entity.CompraValesEntity;
import Api.Cocesna.ValeControl.Entity.ValeEntity;
import Api.Cocesna.ValeControl.Repository.CompraValesRepository;
import Api.Cocesna.ValeControl.Repository.ValeRepository;
import Api.Cocesna.ValeControl.Service.ValeControlService;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ValeControlServiceTest {

    private ValeRepository repo;
    private CompraValesRepository compraRepo;
    private VehiculoRepository vehiculoRepo;
    private SitioRepository sitioRepo;
    private FacturaCombustibleRepository facturaRepo;
    private UsuarioRepository usuarioRepo;
    private ValeControlService service;

    @BeforeEach
    void setUp() {
        repo = mock(ValeRepository.class);
        compraRepo = mock(CompraValesRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        sitioRepo = mock(SitioRepository.class);
        facturaRepo = mock(FacturaCombustibleRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        service = new ValeControlService(repo, compraRepo, vehiculoRepo, sitioRepo, facturaRepo, usuarioRepo);
        when(usuarioRepo.findByCorreoIgnoreCase(any())).thenReturn(Optional.empty());
        when(repo.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repo.save(any(ValeEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private ValeEntity vale(int id, String codigo, int denom, String estado) {
        ValeEntity v = new ValeEntity();
        v.setIdVale(id);
        v.setCodigo(codigo);
        v.setDenominacion(denom);
        v.setEstado(estado);
        when(repo.findByIdValeIn(List.of(id))).thenReturn(List.of(v));
        when(repo.findById(id)).thenReturn(Optional.of(v));
        return v;
    }

    // ------------------------------------------------------------------ codigos

    @Test
    @DisplayName("Un rango 'X al Y' con el mismo prefijo se expande")
    void expandeRango() {
        assertEquals(List.of("AC10042", "AC10043", "AC10044"), ValeControlService.expandirCodigos("AC10042 al AC10044"));
    }

    @Test
    @DisplayName("Mezcla de rangos y codigos sueltos, sin repetir")
    void mezclaYSinRepetidos() {
        assertEquals(List.of("AB1", "AB2", "FF300", "FF301"), ValeControlService.expandirCodigos("ab1 al ab2, ff300\nFF301 ff300"));
    }

    @Test
    @DisplayName("El rango conserva los ceros a la izquierda")
    void conservaCeros() {
        assertEquals(List.of("007", "008", "009", "010"), ValeControlService.expandirCodigos("007 al 010"));
    }

    @Test
    @DisplayName("Rechaza codigos con caracteres raros y rangos al reves")
    void rechazaInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> ValeControlService.expandirCodigos("AC 10$"));
        assertThrows(IllegalArgumentException.class, () -> ValeControlService.expandirCodigos("AC20 al AC10"));
    }

    @Test
    @DisplayName("Entiende los cupones como los imprime Puma: DEL # AB 25 AL AB 29")
    void cuponesDePuma() {
        List<String> esperado = List.of("AB25", "AB26", "AB27", "AB28", "AB29");
        assertEquals(esperado, ValeControlService.expandirCodigos("DEL # AB 25 AL AB 29"));
        assertEquals(esperado, ValeControlService.expandirCodigos("del # ab 25 al ab 29"));
        assertEquals(esperado, ValeControlService.expandirCodigos("DEL AB25 AL AB29"));
        assertEquals(esperado, ValeControlService.expandirCodigos("AB 25 AL 29"));
        assertEquals(esperado, ValeControlService.expandirCodigos("AB25 AL AB29"));
        assertEquals(List.of("AB25", "AB26", "CD7"), ValeControlService.expandirCodigos("DEL # AB 25 AL AB 26, CD 7"));
        assertEquals(List.of("AB25"), ValeControlService.expandirCodigos("AB 25"));
    }

    @Test
    @DisplayName("Si el texto no se entiende da error y nunca crea vales llamados DEL o AL")
    void cuponesNoEntendidosDanError() {
        for (String malo : List.of("DEL", "AL", "AB25 AL", "AL AB29", "DEL # AL", "AB25 AL CD29", "AB", "hola mundo", "AB25 AL AL AB29")) {
            assertThrows(IllegalArgumentException.class, () -> ValeControlService.expandirCodigos(malo), malo);
        }
    }

    @Test
    @DisplayName("Un texto vacio no da codigos")
    void textoVacio() {
        assertTrue(ValeControlService.expandirCodigos("  ").isEmpty());
        assertTrue(ValeControlService.expandirCodigos(null).isEmpty());
    }

    // ------------------------------------------------------------------ ingreso

    @Test
    @DisplayName("Ingresa un rango por partes con prefijo y ancho")
    void ingresaRango() {
        IngresoValesDTO d = new IngresoValesDTO();
        d.setDenominacion(20);
        d.setPrefijo("ac");
        d.setDesde(5L);
        d.setHasta(7L);
        d.setAncho(4);
        d.setTipo("ac");
        List<ValeDTO> res = service.ingresar(d, "x@x.com");
        assertEquals(List.of("AC0005", "AC0006", "AC0007"), res.stream().map(ValeDTO::getCodigo).toList());
        assertEquals("DISPONIBLE", res.get(0).getEstado());
        assertEquals("AC", res.get(0).getTipo());
        assertEquals(20, res.get(0).getDenominacion());
    }

    @Test
    @DisplayName("Ingresa una lista en texto")
    void ingresaLista() {
        IngresoValesDTO d = new IngresoValesDTO();
        d.setDenominacion(10);
        d.setCodigos("AB77, AB80 al AB81");
        assertEquals(3, service.ingresar(d, "x@x.com").size());
    }

    @Test
    @DisplayName("Solo se aceptan vales de $5, $10 y $20")
    void denominacionValida() {
        IngresoValesDTO d = new IngresoValesDTO();
        d.setDenominacion(15);
        d.setCodigos("X1");
        assertThrows(IllegalArgumentException.class, () -> service.ingresar(d, "x@x.com"));
    }

    @Test
    @DisplayName("No permite repetir un codigo que ya existe")
    void rechazaCodigoExistente() {
        ValeEntity existente = vale(1, "AC1", 20, "DISPONIBLE");
        when(repo.findByCodigoIn(any())).thenReturn(List.of(existente));
        IngresoValesDTO d = new IngresoValesDTO();
        d.setDenominacion(20);
        d.setCodigos("AC1, AC2");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.ingresar(d, "x@x.com"));
        assertTrue(e.getMessage().contains("AC1"));
        verify(repo, never()).saveAll(any());
    }

    @Test
    @DisplayName("Un rango no puede pasar de 500 vales")
    void limiteDeIngreso() {
        IngresoValesDTO d = new IngresoValesDTO();
        d.setDenominacion(5);
        d.setPrefijo("FF");
        d.setDesde(1L);
        d.setHasta(501L);
        assertThrows(IllegalArgumentException.class, () -> service.ingresar(d, "x@x.com"));
    }

    // ------------------------------------------------------------------ estados

    @Test
    @DisplayName("Asignar un vale exige un vehiculo o un sitio, no ambos")
    void asignarExigeUbicacion() {
        vale(1, "AC1", 20, "DISPONIBLE");
        CambioEstadoValeDTO d = new CambioEstadoValeDTO();
        d.setEstado("ASIGNADO");
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, d));
        d.setIdVehiculo(7);
        d.setIdSitio(3);
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, d));
    }

    @Test
    @DisplayName("Asigna un vale a un vehiculo con su fecha")
    void asignaAVehiculo() {
        vale(1, "AC1", 20, "DISPONIBLE");
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(7);
        v.setPlaca("MI-2150");
        when(vehiculoRepo.findById(7)).thenReturn(Optional.of(v));
        CambioEstadoValeDTO d = new CambioEstadoValeDTO();
        d.setEstado("asignado");
        d.setIdVehiculo(7);
        ValeDTO r = service.cambiarEstado(1, d);
        assertEquals("ASIGNADO", r.getEstado());
        assertEquals("MI-2150", r.getPlaca());
        assertEquals(LocalDate.now(), r.getFechaAsignacion());
    }

    @Test
    @DisplayName("Marca un vale como usado ligado a su factura")
    void marcaUsadoConFactura() {
        vale(1, "AC1", 20, "ASIGNADO");
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(9);
        f.setNumeroFactura("18154");
        when(facturaRepo.findById(9)).thenReturn(Optional.of(f));
        CambioEstadoValeDTO d = new CambioEstadoValeDTO();
        d.setEstado("USADO");
        d.setIdFactura(9);
        ValeDTO r = service.cambiarEstado(1, d);
        assertEquals("USADO", r.getEstado());
        assertEquals("18154", r.getNumeroFactura());
    }

    @Test
    @DisplayName("Un vale usado no se anula ni se reasigna sin devolverlo a disponible")
    void usadoNoSeAnula() {
        vale(1, "AC1", 20, "USADO");
        CambioEstadoValeDTO anular = new CambioEstadoValeDTO();
        anular.setEstado("ANULADO");
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, anular));
        CambioEstadoValeDTO devolver = new CambioEstadoValeDTO();
        devolver.setEstado("DISPONIBLE");
        assertEquals("DISPONIBLE", service.cambiarEstado(1, devolver).getEstado());
    }

    @Test
    @DisplayName("Un vale anulado no se puede usar")
    void anuladoNoSeUsa() {
        vale(1, "AC1", 20, "ANULADO");
        CambioEstadoValeDTO d = new CambioEstadoValeDTO();
        d.setEstado("USADO");
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, d));
    }

    @Test
    @DisplayName("Estado desconocido o vale inexistente")
    void estadoYValeInvalidos() {
        vale(1, "AC1", 20, "DISPONIBLE");
        CambioEstadoValeDTO d = new CambioEstadoValeDTO();
        d.setEstado("PERDIDO");
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, d));
        when(repo.findByIdValeIn(List.of(99))).thenReturn(List.of());
        assertThrows(ResourceNotFoundException.class, () -> service.cambiarEstado(99, d));
    }

    @Test
    @DisplayName("Solo se elimina un vale disponible")
    void soloEliminaDisponibles() {
        vale(1, "AC1", 20, "USADO");
        assertThrows(IllegalArgumentException.class, () -> service.eliminar(1));
        vale(2, "AC2", 20, "DISPONIBLE");
        assertDoesNotThrow(() -> service.eliminar(2));
    }

    // ------------------------------------------------------------------ inventario y compras

    @Test
    @DisplayName("El inventario cuenta por denominacion y valora los disponibles")
    void inventario() {
        when(repo.conteoPorDenominacionYEstado()).thenReturn(List.of(
                new Object[]{20, "DISPONIBLE", 27L}, new Object[]{20, "USADO", 5L},
                new Object[]{10, "DISPONIBLE", 68L}, new Object[]{10, "ANULADO", 1L}));
        InventarioValesDTO inv = service.inventario();
        assertEquals(3, inv.filas().size());   // $5 aparece en cero
        assertEquals(95, inv.totalDisponibles());
        assertEquals(new BigDecimal("1220"), inv.valorDisponible());   // 27 x 20 + 68 x 10
        InventarioValesDTO.FilaInventario v20 = inv.filas().stream().filter(f -> f.denominacion() == 20).findFirst().orElseThrow();
        assertEquals(27, v20.disponibles());
        assertEquals(5, v20.usados());
    }

    @Test
    @DisplayName("Una compra deduce el trimestre de la fecha")
    void compraTrimestre() {
        when(compraRepo.save(any(CompraValesEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        CompraValesDTO d = new CompraValesDTO();
        d.setFechaCompra(LocalDate.of(2026, 8, 15));
        d.setMonto(new BigDecimal("3000"));
        CompraValesDTO r = service.crearCompra(d, "x@x.com");
        assertEquals("2026-T3", r.getTrimestre());
        assertEquals(new BigDecimal("3000.00"), r.getMonto());
    }

    private static CompraValesDTO dtoCompra(LocalDate fecha, String trimestre, String monto) {
        CompraValesDTO d = new CompraValesDTO();
        d.setFechaCompra(fecha);
        d.setTrimestre(trimestre);
        d.setMonto(new BigDecimal(monto));
        return d;
    }

    @Test
    @DisplayName("Se registran compras de cualquier trimestre (1.o al 4.o), a mano")
    void compraDeCualquierTrimestre() {
        when(compraRepo.save(any(CompraValesEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        for (String t : List.of("2026-T1", "2026-T2", "2026-T3", "2026-T4", "2025-T4")) {
            assertEquals(t, service.crearCompra(dtoCompra(LocalDate.of(2026, 1, 10), t, "1500"), "x@x.com").getTrimestre());
        }
    }

    @Test
    @DisplayName("Editar una compra cambia sus datos y conserva quien la registro")
    void editarCompra() {
        CompraValesEntity c = new CompraValesEntity();
        c.setIdCompra(4);
        c.setFechaCompra(LocalDate.of(2026, 7, 1));
        c.setTrimestre("2026-T3");
        c.setMonto(new BigDecimal("3000.00"));
        Api.Cocesna.Usuario.Entity.UsuarioEntity quien = new Api.Cocesna.Usuario.Entity.UsuarioEntity();
        c.setRegistradaPor(quien);
        when(compraRepo.findById(4)).thenReturn(Optional.of(c));
        when(compraRepo.save(any(CompraValesEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        CompraValesDTO d = dtoCompra(LocalDate.of(2026, 10, 2), "2026-T4", "2950");
        d.setReferencia("  Transf. 123  ");
        CompraValesDTO r = service.editarCompra(4, d);
        assertEquals(4, r.getIdCompra());
        assertEquals("2026-T4", r.getTrimestre());
        assertEquals(new BigDecimal("2950.00"), r.getMonto());
        assertEquals("Transf. 123", c.getReferencia().trim());
        assertSame(quien, c.getRegistradaPor());
        verify(compraRepo, never()).delete(any());
    }

    @Test
    @DisplayName("Editar una compra que no existe, o con fecha futura, da error")
    void editarCompraInvalida() {
        when(compraRepo.findById(99)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.editarCompra(99, dtoCompra(LocalDate.of(2026, 7, 1), "2026-T3", "10")));
        CompraValesEntity c = new CompraValesEntity();
        c.setIdCompra(5);
        when(compraRepo.findById(5)).thenReturn(Optional.of(c));
        assertThrows(IllegalArgumentException.class, () -> service.editarCompra(5, dtoCompra(LocalDate.now().plusDays(3), "2026-T4", "10")));
    }

    @Test
    @DisplayName("No se elimina una compra que ya tiene vales")
    void compraConValesNoSeElimina() {
        CompraValesEntity c = new CompraValesEntity();
        c.setIdCompra(4);
        when(compraRepo.findById(4)).thenReturn(Optional.of(c));
        when(repo.countByCompra_IdCompra(4)).thenReturn(10L);
        assertThrows(IllegalArgumentException.class, () -> service.eliminarCompra(4));
    }

    // ------------------------------------------------------------------ vinculo con facturas

    @Test
    @DisplayName("Los cupones de la factura marcan los vales como usados; los desconocidos se ignoran")
    void sincronizaConFactura() {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(9);
        f.setFechaEmision(LocalDate.of(2026, 9, 28));
        f.setCupones("AC10042 al AC10043, XX9");
        VehiculoEntity ve = new VehiculoEntity();
        ve.setIdVehiculo(7);
        f.setVehiculo(ve);
        ValeEntity a = vale(1, "AC10042", 20, "DISPONIBLE");
        ValeEntity b = vale(2, "AC10043", 20, "ASIGNADO");
        when(repo.findByFactura_IdFactura(9)).thenReturn(new ArrayList<>());
        when(repo.findByCodigoIn(any())).thenReturn(List.of(a, b));
        assertEquals(2, service.sincronizarConFactura(f));
        assertEquals("USADO", a.getEstado());
        assertSame(f, a.getFactura());
        assertEquals(LocalDate.of(2026, 9, 28), a.getFechaUso());
        assertSame(ve, a.getVehiculo());
    }

    @Test
    @DisplayName("Al editar los cupones, los vales que ya no estan vuelven a disponible")
    void liberaLosQueSeQuitaron() {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(9);
        f.setCupones(null);
        ValeEntity previo = vale(1, "AC1", 20, "USADO");
        previo.setFactura(f);
        when(repo.findByFactura_IdFactura(9)).thenReturn(List.of(previo));
        assertEquals(0, service.sincronizarConFactura(f));
        assertEquals("DISPONIBLE", previo.getEstado());
        assertNull(previo.getFactura());
    }

    @Test
    @DisplayName("Un vale anulado o usado en otra factura no se toca")
    void noPisaValesAjenos() {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(9);
        f.setCupones("A1, A2");
        FacturaCombustibleEntity otra = new FacturaCombustibleEntity();
        otra.setIdFactura(3);
        ValeEntity anulado = vale(1, "A1", 5, "ANULADO");
        ValeEntity deOtra = vale(2, "A2", 5, "USADO");
        deOtra.setFactura(otra);
        when(repo.findByFactura_IdFactura(9)).thenReturn(new ArrayList<>());
        when(repo.findByCodigoIn(any())).thenReturn(List.of(anulado, deOtra));
        assertEquals(0, service.sincronizarConFactura(f));
        assertSame(otra, deOtra.getFactura());
    }

    @Test
    @DisplayName("Un texto de cupones que no se puede interpretar no rompe la factura")
    void cuponesRaros() {
        FacturaCombustibleEntity f = new FacturaCombustibleEntity();
        f.setIdFactura(9);
        f.setCupones("vales varios (ver nota)");
        when(repo.findByFactura_IdFactura(9)).thenReturn(new ArrayList<>());
        assertEquals(0, service.sincronizarConFactura(f));
    }
}
