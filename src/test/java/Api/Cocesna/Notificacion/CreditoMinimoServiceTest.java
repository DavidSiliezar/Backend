package Api.Cocesna.Notificacion;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Credito.DTO.CreditoVehiculoDTO;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Notificacion.DTO.RecordatorioConfigDTO;
import Api.Cocesna.Notificacion.Entity.NotificacionEntity;
import Api.Cocesna.Notificacion.Service.CreditoMinimoService;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Notificacion.Service.RecordatorioConfigService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CreditoMinimoServiceTest {

    private static final YearMonth PERIODO = YearMonth.of(2026, 11);

    private CreditoService creditos;
    private RecordatorioConfigService config;
    private NotificacionService notificaciones;
    private AsignacionvehiculoRepository asignacionRepo;
    private UsuarioRepository usuarioRepo;
    private CreditoMinimoService servicio;
    private RecordatorioConfigDTO cfg;

    private UsuarioEntity conductor;
    private UsuarioEntity admin;
    private UsuarioEntity tecnico;

    private static UsuarioEntity usuario(int id, String rol) {
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setNombre("U" + id);
        RolEntity r = new RolEntity();
        r.setNombrerol(rol);
        u.setRol(r);
        return u;
    }

    private static CreditoVehiculoDTO credito(int idVehiculo, String monto, String gastado) {
        CreditoVehiculoDTO d = new CreditoVehiculoDTO();
        d.setIdVehiculo(idVehiculo);
        d.setPlaca("P00" + idVehiculo);
        d.setMarca("Toyota");
        d.setModelo("Hilux");
        d.setMonto(new BigDecimal(monto));
        d.setGastado(new BigDecimal(gastado));
        d.setDisponible(new BigDecimal(monto).subtract(new BigDecimal(gastado)));
        return d;
    }

    @BeforeEach
    void setUp() {
        creditos = mock(CreditoService.class);
        config = mock(RecordatorioConfigService.class);
        notificaciones = mock(NotificacionService.class);
        asignacionRepo = mock(AsignacionvehiculoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        servicio = new CreditoMinimoService(creditos, config, notificaciones, asignacionRepo, usuarioRepo);

        cfg = new RecordatorioConfigDTO();
        cfg.setCreditoMinimoActivo(true);
        cfg.setCreditoMinimoMonto(new BigDecimal("20.00"));
        cfg.setCreditoMinimoPorcentaje(20);
        when(config.obtener()).thenReturn(cfg);

        conductor = usuario(7, "Conductor");
        admin = usuario(1, "Administrador");
        tecnico = usuario(2, "Técnico de Mantenimiento");
        when(usuarioRepo.findByRol_NombrerolIn(NotificacionService.ROLES_GESTION)).thenReturn(List.of(admin, tecnico));
        when(notificaciones.notificar(any(), anyString(), anyString(), anyString(), any(), any()))
                .thenReturn(Optional.of(new NotificacionEntity()));
    }

    private void asignado(int idVehiculo, UsuarioEntity u, String observaciones) {
        AsignacionvehiculoEntity a = new AsignacionvehiculoEntity();
        a.setUsuario(u);
        a.setObservaciones(observaciones);
        when(asignacionRepo.findByVehiculoId(idVehiculo)).thenReturn(List.of(a));
    }

    @Test
    @DisplayName("Se detecta el nivel: por monto, por porcentaje, agotado, o sin aviso")
    void niveles() {
        // $20 de umbral o 20 %
        assertEquals("minimo", CreditoMinimoService.nivel(credito(1, "400.00", "385.00"), cfg), "$15 <= $20");
        assertEquals("minimo", CreditoMinimoService.nivel(credito(1, "400.00", "330.00"), cfg), "17.5 % <= 20 %");
        assertNull(CreditoMinimoService.nivel(credito(1, "400.00", "200.00"), cfg), "50 % disponible");
        assertEquals("agotado", CreditoMinimoService.nivel(credito(1, "400.00", "400.00"), cfg));
        assertEquals("agotado", CreditoMinimoService.nivel(credito(1, "400.00", "450.00"), cfg), "excedido");
        assertNull(CreditoMinimoService.nivel(credito(1, "0.00", "0.00"), cfg), "sin crédito asignado no hay aviso");

        cfg.setCreditoMinimoMonto(BigDecimal.ZERO); // solo porcentaje
        assertEquals("minimo", CreditoMinimoService.nivel(credito(1, "100.00", "85.00"), cfg), "15 % <= 20 %");
        assertNull(CreditoMinimoService.nivel(credito(1, "100.00", "70.00"), cfg), "30 % disponible");

        cfg.setCreditoMinimoPorcentaje(0); // ningún criterio activo: solo avisa si se agota
        assertNull(CreditoMinimoService.nivel(credito(1, "100.00", "99.00"), cfg));
        assertEquals("agotado", CreditoMinimoService.nivel(credito(1, "100.00", "100.00"), cfg));
    }

    @Test
    @DisplayName("Al llegar al mínimo avisa al conductor asignado y a administradores y técnicos, con su pantalla")
    void avisaAConductorYGestion() {
        asignado(5, conductor, "CONDUCTOR_ACTUAL");
        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "390.00")));

        assertEquals(3, servicio.revisar(PERIODO));

        ArgumentCaptor<String> clave = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> mensaje = ArgumentCaptor.forClass(String.class);
        verify(notificaciones, times(3)).notificar(any(), eq(CreditoMinimoService.TIPO_MINIMO), anyString(), mensaje.capture(), url.capture(), clave.capture());
        assertTrue(clave.getAllValues().containsAll(List.of("CRED-5-2026-11-minimo-7", "CRED-5-2026-11-minimo-1", "CRED-5-2026-11-minimo-2")));
        assertTrue(url.getAllValues().contains("/pages/conductor/combustible.html"));
        assertTrue(url.getAllValues().contains("/pages/creditos.html"));
        assertTrue(mensaje.getAllValues().get(0).contains("P005"));
        assertTrue(mensaje.getAllValues().get(0).contains("$10.00 de $400.00"));
    }

    @Test
    @DisplayName("Si el crédito se agota se envía un aviso distinto (con otra clave única)")
    void agotado() {
        asignado(5, conductor, null);
        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "400.00")));

        assertEquals(3, servicio.revisar(PERIODO));

        verify(notificaciones, times(3)).notificar(any(), eq(CreditoMinimoService.TIPO_AGOTADO), anyString(), contains("consumió"), anyString(),
                argThat(k -> k != null && k.contains("-agotado-")));
    }

    @Test
    @DisplayName("Sin aviso si el crédito está por encima del mínimo, si la función está desactivada o el conductor es histórico")
    void sinAviso() {
        asignado(5, conductor, null);
        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "100.00")));
        assertEquals(0, servicio.revisar(PERIODO));

        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "395.00")));
        cfg.setCreditoMinimoActivo(false);
        assertEquals(0, servicio.revisar(PERIODO));
        verify(notificaciones, never()).notificar(any(), anyString(), anyString(), anyString(), any(), any());

        // Un conductor histórico no recibe el aviso; sí la gestión
        cfg.setCreditoMinimoActivo(true);
        asignado(5, conductor, "HISTORIAL_VEHICULO");
        assertEquals(2, servicio.revisar(PERIODO));
    }

    @Test
    @DisplayName("Revisar sin fallar nunca lanza excepciones aunque el servicio de créditos falle")
    void nuncaLanza() {
        when(creditos.resumenPorVehiculo(anyString(), anyString())).thenThrow(new IllegalStateException("db"));
        assertDoesNotThrow(() -> servicio.revisarMesActualSinFallar());
    }
}
