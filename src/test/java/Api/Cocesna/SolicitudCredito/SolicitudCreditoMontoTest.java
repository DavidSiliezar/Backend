package Api.Cocesna.SolicitudCredito;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Notificacion.DTO.SolicitudCreditoDTO;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.PrecioCombustible.Entity.PrecioCombustibleEntity;
import Api.Cocesna.PrecioCombustible.Repository.PrecioCombustibleRepository;
import Api.Cocesna.PrecioCombustible.Service.PrecioCombustibleService;
import Api.Cocesna.SolicitudCredito.Entity.SolicitudCreditoEntity;
import Api.Cocesna.SolicitudCredito.Repository.SolicitudCreditoRepository;
import Api.Cocesna.SolicitudCredito.Service.SolicitudCreditoService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SolicitudCreditoMontoTest {

    private SolicitudCreditoRepository repo;
    private PrecioCombustibleRepository precioRepo;
    private AsignacionvehiculoRepository asignacionRepo;
    private NotificacionService notificaciones;
    private SolicitudCreditoService service;
    private VehiculoEntity vehiculo;
    private CreditoService creditoService;

    @BeforeEach
    void setUp() {
        repo = mock(SolicitudCreditoRepository.class);
        precioRepo = mock(PrecioCombustibleRepository.class);
        asignacionRepo = mock(AsignacionvehiculoRepository.class);
        notificaciones = mock(NotificacionService.class);
        UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);

        UsuarioEntity conductor = new UsuarioEntity();
        conductor.setIdUsuario(7);
        conductor.setNombre("Ana");
        conductor.setApellido("López");
        when(usuarioRepo.findByCorreoIgnoreCase("ana@cocesna.org")).thenReturn(Optional.of(conductor));

        vehiculo = new VehiculoEntity();
        vehiculo.setIdVehiculo(3);
        vehiculo.setPlaca("P123456");
        vehiculo.setTipocombustible("Diésel");
        AsignacionvehiculoEntity asignacion = new AsignacionvehiculoEntity();
        asignacion.setVehiculo(vehiculo);
        when(asignacionRepo.findByUsuarioId(7)).thenReturn(List.of(asignacion));

        when(repo.save(any(SolicitudCreditoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(notificaciones.notificarGestion(anyString(), anyString(), anyString(), anyString())).thenReturn(2);

        creditoService = mock(CreditoService.class);
        disponible("0.00");
        service = new SolicitudCreditoService(repo, usuarioRepo, asignacionRepo, notificaciones,
                creditoService, new PrecioCombustibleService(precioRepo, usuarioRepo));
    }

    private void disponible(String valor) {
        Api.Cocesna.Credito.DTO.CreditoVehiculoDTO fila = new Api.Cocesna.Credito.DTO.CreditoVehiculoDTO();
        fila.setMonto(new BigDecimal("100.00"));
        fila.setDisponible(new BigDecimal(valor));
        when(creditoService.creditoDelVehiculo(anyString(), any(), any())).thenReturn(fila);
    }

    private static PrecioCombustibleEntity precio(String tipo, String valor) {
        PrecioCombustibleEntity p = new PrecioCombustibleEntity();
        p.setTipoCombustible(tipo);
        p.setPrecio(new BigDecimal(valor));
        return p;
    }

    private static SolicitudCreditoDTO galones(double g) {
        SolicitudCreditoDTO dto = new SolicitudCreditoDTO();
        dto.setGalones(g);
        return dto;
    }

    @Test
    @DisplayName("El monto de la solicitud se calcula con el precio del galón configurado en la web")
    void montoEsGalonesPorPrecioWeb() {
        when(precioRepo.findById("Diésel")).thenReturn(Optional.of(precio("Diésel", "4.150")));

        assertEquals(2, service.crear(galones(12.5), "ana@cocesna.org"));

        ArgumentCaptor<SolicitudCreditoEntity> captor = ArgumentCaptor.forClass(SolicitudCreditoEntity.class);
        verify(repo).save(captor.capture());
        assertEquals(new BigDecimal("12.50"), captor.getValue().getGalones());
        assertEquals(new BigDecimal("51.88"), captor.getValue().getMonto());
    }

    @Test
    @DisplayName("Gasolina usa el precio Regular y, si falta, el Súper")
    void gasolinaUsaRegularOSuper() {
        vehiculo.setTipocombustible("Gasolina");
        when(precioRepo.findById("Gasolina Regular")).thenReturn(Optional.empty());
        when(precioRepo.findById("Gasolina Súper")).thenReturn(Optional.of(precio("Gasolina Súper", "4.500")));

        service.crear(galones(10), "ana@cocesna.org");

        ArgumentCaptor<SolicitudCreditoEntity> captor = ArgumentCaptor.forClass(SolicitudCreditoEntity.class);
        verify(repo).save(captor.capture());
        assertEquals(new BigDecimal("45.00"), captor.getValue().getMonto());
    }

    @Test
    @DisplayName("Sin precio configurado en la web la solicitud se rechaza")
    void sinPrecioSeRechaza() {
        when(precioRepo.findById(anyString())).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.crear(galones(5), "ana@cocesna.org"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Sin galones la solicitud se rechaza")
    void sinGalonesSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> service.crear(new SolicitudCreditoDTO(), "ana@cocesna.org"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("No permite solicitar si el crédito disponible ya cubre el monto pedido")
    void rechazaSiYaTieneCreditoSuficiente() {
        when(precioRepo.findById("Diésel")).thenReturn(Optional.of(precio("Diésel", "4.000")));
        disponible("60.00");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.crear(galones(10), "ana@cocesna.org"));

        assertTrue(ex.getMessage().contains("crédito de combustible suficiente"));
        verify(repo, never()).save(any());
        verify(notificaciones, never()).notificarGestion(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Permite solicitar cuando el monto pedido supera lo que queda de crédito")
    void permiteSiPideMasDeLoDisponible() {
        when(precioRepo.findById("Diésel")).thenReturn(Optional.of(precio("Diésel", "4.000")));
        disponible("30.00");

        service.crear(galones(10), "ana@cocesna.org");

        verify(repo).save(any(SolicitudCreditoEntity.class));
    }

    @Test
    @DisplayName("Permite solicitar cuando el crédito está agotado")
    void permiteSiElCreditoEstaAgotado() {
        when(precioRepo.findById("Diésel")).thenReturn(Optional.of(precio("Diésel", "4.000")));
        disponible("0.00");

        service.crear(galones(1), "ana@cocesna.org");

        verify(repo).save(any(SolicitudCreditoEntity.class));
    }

    @Test
    @DisplayName("Se puede eliminar una solicitud en cualquier estado y falla si no existe")
    void eliminaSolicitudes() {
        for (String estado : List.of("Pendiente", "Aprobada", "Rechazada")) {
            SolicitudCreditoEntity s = new SolicitudCreditoEntity();
            s.setEstado(estado);
            when(repo.findById(5)).thenReturn(Optional.of(s));
            service.eliminar(5);
            verify(repo).delete(s);
            reset(repo);
        }
        when(repo.findById(99)).thenReturn(Optional.empty());
        assertThrows(Api.Cocesna.Exception.ResourceNotFoundException.class, () -> service.eliminar(99));
    }

    private SolicitudCreditoEntity pendiente(String monto) {
        SolicitudCreditoEntity s = new SolicitudCreditoEntity();
        s.setIdSolicitud(11);
        s.setEstado(SolicitudCreditoEntity.PENDIENTE);
        s.setVehiculo(vehiculo);
        s.setMonto(new BigDecimal(monto));
        UsuarioEntity conductor = new UsuarioEntity();
        conductor.setIdUsuario(7);
        s.setConductor(conductor);
        when(repo.findById(11)).thenReturn(Optional.of(s));
        return s;
    }

    @Test
    @DisplayName("Al aprobar sin monto solo se suma lo que falta: tiene 60 y pidió 70, se aprueban 10")
    void apruebaSoloLoQueFalta() {
        disponible("60.00");
        pendiente("70.00");

        Api.Cocesna.SolicitudCredito.DTO.SolicitudCreditoVistaDTO vista = service.aprobar(11, null, "admin@cocesna.org");

        verify(creditoService).sumarAlMesActual(eq(CreditoService.COMBUSTIBLE), eq(3), eq(new BigDecimal("10.00")), anyString());
        assertEquals(new BigDecimal("10.00"), vista.getMontoAprobado());
    }

    @Test
    @DisplayName("Con crédito agotado se aprueba el monto completo pedido")
    void apruebaTodoSiNoHayDisponible() {
        disponible("0.00");
        pendiente("70.00");

        service.aprobar(11, null, "admin@cocesna.org");

        verify(creditoService).sumarAlMesActual(eq(CreditoService.COMBUSTIBLE), eq(3), eq(new BigDecimal("70.00")), anyString());
    }

    @Test
    @DisplayName("Si el disponible ya cubre lo pedido no se aprueba solo; con monto explícito sí")
    void sinFaltanteRequiereMontoExplicito() {
        disponible("80.00");
        pendiente("70.00");

        assertThrows(IllegalArgumentException.class, () -> service.aprobar(11, null, "admin@cocesna.org"));
        verify(creditoService, never()).sumarAlMesActual(anyString(), any(), any(), anyString());
    }

    @Test
    @DisplayName("La bandeja muestra el disponible actual y el monto sugerido de las pendientes")
    void listaConSugerido() {
        disponible("60.00");
        SolicitudCreditoEntity entidad = pendiente("70.00");
        when(repo.listar(SolicitudCreditoEntity.PENDIENTE)).thenReturn(List.of(entidad));

        Api.Cocesna.SolicitudCredito.DTO.SolicitudCreditoVistaDTO fila = service.listar("Pendiente").get(0);

        assertEquals(new BigDecimal("60.00"), fila.getDisponibleActual());
        assertEquals(new BigDecimal("10.00"), fila.getMontoSugerido());
    }
}
