package Api.Cocesna.Notificacion;

import Api.Cocesna.Notificacion.Entity.NotificacionEntity;
import Api.Cocesna.Notificacion.Repository.NotificacionRepository;
import Api.Cocesna.Notificacion.Repository.PushSuscripcionRepository;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Notificacion.Service.PushService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** La campanita de la web y de la app móvil se actualiza al instante gracias a la señal /topic/notificaciones. */
class NotificacionTiempoRealTest {

    private NotificacionRepository repo;
    private SimpMessagingTemplate ws;
    private NotificacionService service;
    private UsuarioEntity usuario;

    @BeforeEach
    void setUp() {
        repo = mock(NotificacionRepository.class);
        ws = mock(SimpMessagingTemplate.class);
        UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);
        service = new NotificacionService(repo, mock(PushSuscripcionRepository.class), usuarioRepo, mock(PushService.class), ws);
        when(repo.save(any(NotificacionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        usuario = new UsuarioEntity();
        usuario.setIdUsuario(5);
        usuario.setNombre("Eva");
        usuario.setApellido("Perez");
        usuario.setCorreo("eva@test.com");
        when(usuarioRepo.findByCorreoIgnoreCase("eva@test.com")).thenReturn(Optional.of(usuario));
    }

    @Test
    @DisplayName("Crear una notificación emite la señal en tiempo real")
    void emiteAlCrear() {
        Optional<NotificacionEntity> n = service.notificar(usuario, "FALLA_NUEVA", "Titulo", "Mensaje", "/pages/x.html", null);

        assertTrue(n.isPresent());
        verify(ws).convertAndSend(eq(NotificacionService.TEMA_NOTIFICACIONES), eq((Object) "UPDATE"));
    }

    @Test
    @DisplayName("Un duplicado (misma clave única) o un usuario inactivo no emiten nada")
    void noEmiteSiNoSeCrea() {
        when(repo.existsByClaveUnica("clave-1")).thenReturn(true);
        assertTrue(service.notificar(usuario, "T", "t", "m", null, "clave-1").isEmpty());

        usuario.setActivo(0);
        assertTrue(service.notificar(usuario, "T", "t", "m", null, null).isEmpty());

        verifyNoInteractions(ws);
    }

    @Test
    @DisplayName("Si el canal en tiempo real falla, la notificación igual queda guardada")
    void falloDelCanalNoImpideGuardar() {
        doThrow(new IllegalStateException("broker caído")).when(ws).convertAndSend(anyString(), any(Object.class));

        Optional<NotificacionEntity> n = service.notificar(usuario, "T", "t", "m", null, null);

        assertTrue(n.isPresent());
        verify(repo).save(any(NotificacionEntity.class));
    }

    @Test
    @DisplayName("Marcar como leídas también emite la señal (el contador se actualiza en los demás dispositivos)")
    void emiteAlMarcarLeidas() {
        when(repo.marcarTodasLeidas(5)).thenReturn(3);

        assertEquals(3, service.marcarTodasLeidas("eva@test.com"));

        verify(ws).convertAndSend(eq(NotificacionService.TEMA_NOTIFICACIONES), eq((Object) "UPDATE"));
    }
}
