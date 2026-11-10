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
    @DisplayName("Niveles por consumo: 50 % aviso, 80 % advertencia, 95 % crítico y 100 % agotado")
    void niveles() {
        assertNull(CreditoMinimoService.nivel(credito(1, "400.00", "100.00")), "25 % consumido");
        assertNull(CreditoMinimoService.nivel(credito(1, "400.00", "199.99")), "49.99 % consumido");
        assertEquals("aviso", CreditoMinimoService.nivel(credito(1, "400.00", "200.00")), "50 %");
        assertEquals("aviso", CreditoMinimoService.nivel(credito(1, "400.00", "300.00")), "75 %");
        assertEquals("advertencia", CreditoMinimoService.nivel(credito(1, "400.00", "320.00")), "80 %");
        assertEquals("advertencia", CreditoMinimoService.nivel(credito(1, "400.00", "379.00")), "94.75 %");
        assertEquals("critico", CreditoMinimoService.nivel(credito(1, "400.00", "380.00")), "95 %");
        assertEquals("agotado", CreditoMinimoService.nivel(credito(1, "400.00", "400.00")));
        assertEquals("agotado", CreditoMinimoService.nivel(credito(1, "400.00", "450.00")), "excedido");
        assertNull(CreditoMinimoService.nivel(credito(1, "0.00", "0.00")), "sin crédito asignado no hay aviso");
    }

    @Test
    @DisplayName("Al 95 % se envía el aviso CRÍTICO al conductor asignado y a administradores y técnicos")
    void avisaCriticoAConductorYGestion() {
        asignado(5, conductor, "CONDUCTOR_ACTUAL");
        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "390.00")));

        assertEquals(3, servicio.revisar(PERIODO));

        ArgumentCaptor<String> titulo = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> clave = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> mensaje = ArgumentCaptor.forClass(String.class);
        verify(notificaciones, times(3)).notificar(any(), eq(CreditoMinimoService.TIPO_CRITICO), titulo.capture(), mensaje.capture(), url.capture(), clave.capture());
        assertTrue(clave.getAllValues().containsAll(List.of("CRED-C-5-2026-11-critico-7", "CRED-C-5-2026-11-critico-1", "CRED-C-5-2026-11-critico-2")));
        assertTrue(url.getAllValues().contains("/pages/conductor/combustible.html"));
        assertTrue(url.getAllValues().contains("/pages/creditos.html"));
        assertTrue(titulo.getAllValues().get(0).contains("CRÍTICO"));
        assertTrue(mensaje.getAllValues().get(0).contains("P005"));
        assertTrue(mensaje.getAllValues().get(0).contains("$10.00 de $400.00"));
    }

    @Test
    @DisplayName("Al 50 % y al 80 % se envían avisos distintos, también para el crédito de mantenimiento")
    void avisoYAdvertencia() {
        asignado(5, conductor, null);
        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "200.00")));
        when(creditos.resumenPorVehiculo("Mantenimiento", "2026-11")).thenReturn(List.of(credito(5, "100.00", "85.00")));

        assertEquals(6, servicio.revisar(PERIODO));

        verify(notificaciones, times(3)).notificar(any(), eq(CreditoMinimoService.TIPO_AVISO), contains("50 %"), anyString(), anyString(),
                argThat(k -> k != null && k.startsWith("CRED-C-5-2026-11-aviso-")));
        verify(notificaciones, times(3)).notificar(any(), eq(CreditoMinimoService.TIPO_ADVERTENCIA), contains("80 %"), anyString(), anyString(),
                argThat(k -> k != null && k.startsWith("CRED-M-5-2026-11-advertencia-")));
        verify(notificaciones).notificar(eq(conductor), eq(CreditoMinimoService.TIPO_ADVERTENCIA), anyString(), anyString(),
                eq("/pages/conductor/mantenimiento.html"), anyString());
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
    @DisplayName("Sin aviso por debajo del 50 %, si la función está desactivada o el conductor es histórico")
    void sinAviso() {
        asignado(5, conductor, null);
        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "100.00")));
        assertEquals(0, servicio.revisar(PERIODO));

        when(creditos.resumenPorVehiculo("Combustible", "2026-11")).thenReturn(List.of(credito(5, "400.00", "395.00")));
        cfg.setCreditoMinimoActivo(false);
        assertEquals(0, servicio.revisar(PERIODO));
        verify(notificaciones, never()).notificar(any(), anyString(), anyString(), anyString(), any(), any());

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
