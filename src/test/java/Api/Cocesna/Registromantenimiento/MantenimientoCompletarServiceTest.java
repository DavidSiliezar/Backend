package Api.Cocesna.Registromantenimiento;

import Api.Cocesna.Credito.DTO.CreditoVehiculoDTO;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import Api.Cocesna.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import Api.Cocesna.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import Api.Cocesna.Estadomantenimiento.Repository.EstadomantenimientoRepository;
import Api.Cocesna.Exception.CreditoInsuficienteException;
import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Registromantenimiento.Service.MantenimientoCompletarService;
import Api.Cocesna.Registromantenimiento.Service.RegistromantenimientoService;
import Api.Cocesna.Servicios.Entity.ServicioEntity;
import Api.Cocesna.Servicios.Repository.ServicioRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MantenimientoCompletarServiceTest {

    private RegistromantenimientoRepository repo;
    private RegistromantenimientoService registroService;
    private EstadomantenimientoRepository estadoRepo;
    private DetallemantenimientoRepository detalleRepo;
    private ServicioRepository servicioRepo;
    private CreditoService creditoService;
    private MantenimientoCompletarService service;

    @BeforeEach
    void preparar() {
        repo = mock(RegistromantenimientoRepository.class);
        registroService = mock(RegistromantenimientoService.class);
        estadoRepo = mock(EstadomantenimientoRepository.class);
        detalleRepo = mock(DetallemantenimientoRepository.class);
        servicioRepo = mock(ServicioRepository.class);
        creditoService = mock(CreditoService.class);
        service = new MantenimientoCompletarService(repo, registroService, estadoRepo, detalleRepo, servicioRepo, creditoService, mock(UsuarioRepository.class));

        EstadomantenimientoEntity completado = new EstadomantenimientoEntity();
        completado.setIdEstadomantenimiento(3);
        when(estadoRepo.getReferenceById(3)).thenReturn(completado);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(registroService.convertirADTO(any())).thenReturn(new RegistromantenimientoDTO());
        when(servicioRepo.findByNombremantenimiento(any())).thenReturn(Optional.of(new ServicioEntity()));
    }

    private static Date dia(LocalDate fecha) {
        return Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private RegistromantenimientoEntity registro(LocalDate entrada, int estado) {
        VehiculoEntity vehiculo = new VehiculoEntity();
        vehiculo.setIdVehiculo(7);
        EstadomantenimientoEntity e = new EstadomantenimientoEntity();
        e.setIdEstadomantenimiento(estado);
        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        r.setIdRegistromantenimiento(10);
        r.setVehiculo(vehiculo);
        r.setFechaentrada(dia(entrada));
        r.setEstadoMantenimiento(e);
        when(repo.findById(10)).thenReturn(Optional.of(r));
        return r;
    }

    private void credito(String monto, String disponible) {
        CreditoVehiculoDTO fila = new CreditoVehiculoDTO();
        fila.setPlaca("P85-952");
        fila.setMonto(new BigDecimal(monto));
        fila.setDisponible(new BigDecimal(disponible));
        when(creditoService.creditoMantenimientoDelVehiculo(anyInt(), any())).thenReturn(fila);
    }

    @Test
    void entradaFuturaSeAdelantaAHoyParaNoViolarElTrigger() {
        LocalDate hoy = LocalDate.now();
        RegistromantenimientoEntity r = registro(hoy.plusDays(20), 1);
        credito("500.00", "500.00");
        when(detalleRepo.listarPorRegistro(10)).thenReturn(new ArrayList<>());

        service.completar(10, 120.0, "admin@cocesna.org");

        assertEquals(dia(hoy), r.getFechaentrada());
        assertFalse(r.getFechasalida().before(r.getFechaentrada()));
        assertEquals(3, r.getEstadoMantenimiento().getIdEstadomantenimiento());
    }

    @Test
    void creaElDetalleConElCostoCuandoNoExiste() {
        registro(LocalDate.now(), 1);
        credito("500.00", "500.00");
        when(detalleRepo.listarPorRegistro(10)).thenReturn(new ArrayList<>());

        service.completar(10, 120.5, null);

        verify(detalleRepo).save(org.mockito.ArgumentMatchers.argThat(d -> d.getCosto() == 120.5 && d.getCantidad() == 1));
    }

    @Test
    void rechazaCostoMayorAlCreditoDisponible() {
        registro(LocalDate.now(), 1);
        credito("100.00", "40.00");
        when(detalleRepo.listarPorRegistro(10)).thenReturn(new ArrayList<>());

        CreditoInsuficienteException ex = assertThrows(CreditoInsuficienteException.class, () -> service.completar(10, 75.0, null));

        assertTrue(ex.getMessage().contains("Créditos"));
        assertEquals(new BigDecimal("40.00"), ex.getDisponible());
        verify(repo, never()).save(any());
        verify(detalleRepo, never()).save(any());
    }

    @Test
    void permiteCostoIgualAlDisponible() {
        registro(LocalDate.now(), 1);
        credito("100.00", "75.00");
        when(detalleRepo.listarPorRegistro(10)).thenReturn(new ArrayList<>());

        service.completar(10, 75.0, null);

        verify(repo).save(any());
    }

    @Test
    void elCostoYaRegistradoEnElMesNoSeCuentaDosVeces() {
        registro(LocalDate.now(), 1);
        credito("100.00", "10.00");
        DetallemantenimientoEntity previo = new DetallemantenimientoEntity();
        previo.setIdDetallemantenimiento(1);
        previo.setCosto(60.0);
        List<DetallemantenimientoEntity> detalles = new ArrayList<>(List.of(previo));
        when(detalleRepo.listarPorRegistro(10)).thenReturn(detalles);

        service.completar(10, 70.0, null);

        assertEquals(70.0, previo.getCosto());
    }

    @Test
    void sinCreditoAsignadoRechazaCualquierCostoPositivo() {
        registro(LocalDate.now(), 1);
        credito("0.00", "0.00");
        when(detalleRepo.listarPorRegistro(10)).thenReturn(new ArrayList<>());

        CreditoInsuficienteException ex = assertThrows(CreditoInsuficienteException.class, () -> service.completar(10, 1.0, null));

        assertTrue(ex.getMessage().contains("no tiene crédito"));
    }

    @Test
    void costoCeroSeCompletaSinConsultarCredito() {
        registro(LocalDate.now(), 1);
        when(detalleRepo.listarPorRegistro(10)).thenReturn(new ArrayList<>());

        service.completar(10, 0.0, null);

        verify(creditoService, never()).creditoMantenimientoDelVehiculo(anyInt(), any());
        verify(repo).save(any());
    }

    @Test
    void rechazaCostosInvalidosYEstadosNoCompletables() {
        registro(LocalDate.now(), 3);
        assertThrows(IllegalArgumentException.class, () -> service.completar(10, -5.0, null));
        assertThrows(IllegalArgumentException.class, () -> service.completar(10, null, null));
        assertThrows(IllegalArgumentException.class, () -> service.completar(10, 10.0, null));
        registro(LocalDate.now(), 4);
        assertThrows(IllegalArgumentException.class, () -> service.completar(10, 10.0, null));
    }
}
