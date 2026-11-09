package Api.Cocesna.Notificacion;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Notificacion.DTO.NotificacionDTO;
import Api.Cocesna.Notificacion.Entity.NotificacionEntity;
import Api.Cocesna.Notificacion.Repository.NotificacionRepository;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Notificacion.Service.PushService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/** Bandeja de notificaciones: nuevas y leídas, eliminar, historial y borrado lógico (sobre H2). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({NotificacionService.class, PushService.class})
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class NotificacionBandejaTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    org.springframework.messaging.simp.SimpMessagingTemplate mensajeria;

    @Autowired TestEntityManager em;
    @Autowired NotificacionService servicio;
    @Autowired NotificacionRepository repo;

    private UsuarioEntity ana;
    private UsuarioEntity beto;

    @BeforeEach
    void sembrar() {
        RolEntity rol = new RolEntity();
        rol.setNombrerol("Conductor");
        em.persist(rol);
        ana = usuario(rol, "ana@test.com", "A1", "00000000-1", "7000-0001");
        beto = usuario(rol, "beto@test.com", "B1", "00000000-2", "7000-0002");
        em.flush();
    }

    private UsuarioEntity usuario(RolEntity rol, String correo, String carnet, String dui, String tel) {
        UsuarioEntity u = new UsuarioEntity();
        u.setNombre("Nombre");
        u.setApellido("Apellido");
        u.setCarnet(carnet);
        u.setDui(dui);
        u.setTelefono(tel);
        u.setCorreo(correo);
        u.setPasswordhash("x");
        u.setRol(rol);
        return em.persist(u);
    }

    private NotificacionEntity nueva(UsuarioEntity u, String titulo, String clave) {
        return servicio.notificar(u, "SISTEMA", titulo, "mensaje " + titulo, "/pages/x.html", clave).orElseThrow();
    }

    private long total(String correo, String estado) {
        return servicio.listar(correo, estado, 0, 50).getTotalElements();
    }

    @Test
    @DisplayName("La bandeja separa nuevas y leídas, y el historial las muestra todas")
    void nuevasLeidasYHistorial() {
        NotificacionEntity a = nueva(ana, "uno", null);
        nueva(ana, "dos", null);
        nueva(ana, "tres", null);
        nueva(beto, "de beto", null);

        assertEquals(3, servicio.contarNoLeidas("ana@test.com"));
        servicio.marcarLeida("ana@test.com", a.getIdNotificacion());

        assertEquals(2, servicio.contarNoLeidas("ana@test.com"));
        assertEquals(2, total("ana@test.com", "nuevas"));
        assertEquals(1, total("ana@test.com", "leidas"));
        assertEquals(3, total("ana@test.com", "todas"));
        assertEquals(1, total("beto@test.com", "todas"), "cada usuario ve solo lo suyo");

        // El historial viene de la más reciente a la más antigua
        assertEquals("tres", servicio.listar("ana@test.com", "todas", 0, 50).getContent().get(0).getTitulo());
        assertThrows(IllegalArgumentException.class, () -> servicio.listar("ana@test.com", "raras", 0, 10));
    }

    @Test
    @DisplayName("Eliminar quita la notificación solo de la bandeja de su dueño")
    void eliminarUna() {
        NotificacionEntity a = nueva(ana, "uno", null);
        NotificacionEntity b = nueva(beto, "de beto", null);

        // No se puede eliminar la de otra persona
        assertThrows(ResourceNotFoundException.class, () -> servicio.eliminar("ana@test.com", b.getIdNotificacion()));

        servicio.eliminar("ana@test.com", a.getIdNotificacion());
        assertEquals(0, total("ana@test.com", "todas"));
        assertEquals(0, servicio.contarNoLeidas("ana@test.com"), "una eliminada ya no cuenta como nueva");
        assertEquals(1, total("beto@test.com", "todas"));
        // ya eliminada: no se puede volver a eliminar ni marcar
        assertThrows(ResourceNotFoundException.class, () -> servicio.eliminar("ana@test.com", a.getIdNotificacion()));
        assertThrows(ResourceNotFoundException.class, () -> servicio.marcarLeida("ana@test.com", a.getIdNotificacion()));
    }

    @Test
    @DisplayName("Eliminar las leídas conserva las nuevas; eliminar todas vacía la bandeja")
    void eliminarVarias() {
        NotificacionEntity a = nueva(ana, "uno", null);
        NotificacionEntity b = nueva(ana, "dos", null);
        nueva(ana, "tres", null);
        nueva(beto, "de beto", null);
        servicio.marcarLeida("ana@test.com", a.getIdNotificacion());
        servicio.marcarLeida("ana@test.com", b.getIdNotificacion());

        assertEquals(2, servicio.eliminarVarias("ana@test.com", "leidas"));
        assertEquals(1, total("ana@test.com", "todas"));
        assertEquals(1, servicio.contarNoLeidas("ana@test.com"));

        assertEquals(1, servicio.eliminarVarias("ana@test.com", "todas"));
        assertEquals(0, total("ana@test.com", "todas"));
        assertEquals(1, total("beto@test.com", "todas"), "no toca las de otros usuarios");
        assertThrows(IllegalArgumentException.class, () -> servicio.eliminarVarias("ana@test.com", "otras"));
    }

    @Test
    @DisplayName("Un recordatorio eliminado no se vuelve a enviar (borrado lógico) y se depura al pasar 30 días")
    void borradoLogico() {
        NotificacionEntity a = nueva(ana, "recordatorio", "MANT-1-DIA-1");
        servicio.eliminar("ana@test.com", a.getIdNotificacion());

        assertTrue(servicio.notificar(ana, "SISTEMA", "otra vez", "m", null, "MANT-1-DIA-1").isEmpty(),
                "la misma clave no genera otro aviso aunque se haya eliminado");
        assertEquals(0, total("ana@test.com", "todas"));

        // Reciente: se conserva la fila. Antigua: la limpieza la borra de verdad.
        servicio.limpiarEliminadas();
        assertTrue(repo.existsByClaveUnica("MANT-1-DIA-1"));
        NotificacionEntity vieja = repo.findById(a.getIdNotificacion()).orElseThrow();
        vieja.setFechaCreacion(new Date(System.currentTimeMillis() - 40L * 24 * 3600 * 1000));
        repo.saveAndFlush(vieja);
        servicio.limpiarEliminadas();
        assertFalse(repo.existsByClaveUnica("MANT-1-DIA-1"));
    }

    @Test
    @DisplayName("La limpieza no toca las notificaciones que el usuario no eliminó (historial)")
    void historialSeConserva() {
        NotificacionEntity vieja = nueva(ana, "antigua", null);
        vieja.setFechaCreacion(new Date(System.currentTimeMillis() - 90L * 24 * 3600 * 1000));
        repo.saveAndFlush(vieja);

        servicio.limpiarEliminadas();

        assertEquals(1, total("ana@test.com", "todas"));
        NotificacionDTO dto = servicio.listar("ana@test.com", "todas", 0, 10).getContent().get(0);
        assertEquals("antigua", dto.getTitulo());
        assertFalse(Boolean.TRUE.equals(dto.getLeida()));
    }
}
