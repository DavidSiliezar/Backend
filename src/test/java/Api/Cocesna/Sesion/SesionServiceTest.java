package Api.Cocesna.Sesion;

import Api.Cocesna.Security.JwtService;
import Api.Cocesna.Sesion.Entity.SesionEntity;
import Api.Cocesna.Sesion.Repository.SesionRepository;
import Api.Cocesna.Sesion.Service.SesionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(SesionService.class)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class SesionServiceTest {

    @Autowired SesionService service;
    @Autowired SesionRepository repo;
    @Autowired TestEntityManager em;

    private SesionEntity recargar(String id) {
        em.flush();
        em.clear();
        return repo.findById(id).orElseThrow();
    }

    private void moverFechas(String id, Date ultimaActividad, Date expira) {
        em.flush();
        em.clear();
        SesionEntity s = repo.findById(id).orElseThrow();
        if (ultimaActividad != null) s.setFechaUltimaActividad(ultimaActividad);
        if (expira != null) s.setFechaExpira(expira);
        repo.saveAndFlush(s);
        em.clear();
    }

    @Test
    @DisplayName("Cada inicio de sesión crea una sesión nueva, activa y con vigencia de 24 horas")
    void creaSesionesNuevas() {
        String primera = service.crear(1, "web", "10.0.0.1", "Chrome");
        String segunda = service.crear(1, "web", "10.0.0.1", "Chrome");

        assertNotEquals(primera, segunda);
        SesionEntity s = recargar(primera);
        assertEquals(1, s.getActiva());
        assertEquals(JwtService.SESION_MILISEGUNDOS, s.getFechaExpira().getTime() - s.getFechaInicio().getTime());
        assertTrue(service.estaVigente(primera));
        assertTrue(service.estaVigente(segunda));
    }

    @Test
    @DisplayName("Cerrar sesión la invalida en el servidor aunque el token no haya vencido")
    void cerrarInvalida() {
        String id = service.crear(2, "web", null, null);
        assertTrue(service.estaVigente(id));

        service.cerrar(id, SesionService.MOTIVO_CIERRE_MANUAL);

        assertFalse(service.estaVigente(id));
        SesionEntity s = recargar(id);
        assertEquals(0, s.getActiva());
        assertEquals(SesionService.MOTIVO_CIERRE_MANUAL, s.getMotivoCierre());
        assertNotNull(s.getFechaCierre());
    }

    @Test
    @DisplayName("Pasados 45 minutos sin actividad la sesión se cierra por inactividad")
    void inactividad() {
        String id = service.crear(3, "movil", null, null);
        moverFechas(id, new Date(System.currentTimeMillis() - 46L * 60L * 1000L), null);

        assertFalse(service.estaVigente(id));
        assertEquals("INACTIVIDAD", recargar(id).getMotivoCierre());
    }

    @Test
    @DisplayName("El latido de actividad mantiene viva la sesión")
    void actividadRenueva() {
        String id = service.crear(4, "web", null, null);
        moverFechas(id, new Date(System.currentTimeMillis() - 40L * 60L * 1000L), null);

        service.registrarActividad(id);
        em.flush();
        em.clear();

        assertTrue(service.estaVigente(id));
        assertTrue(System.currentTimeMillis() - recargar(id).getFechaUltimaActividad().getTime() < 60_000L);
    }

    @Test
    @DisplayName("Una sesión pasada de las 24 horas expira aunque haya actividad reciente")
    void expiraA24Horas() {
        String id = service.crear(5, "web", null, null);
        moverFechas(id, null, new Date(System.currentTimeMillis() - 1000L));

        assertFalse(service.estaVigente(id));
        assertEquals("EXPIRADA", recargar(id).getMotivoCierre());
    }

    @Test
    @DisplayName("Una sesión inexistente o sin identificador no es vigente y no registra actividad")
    void desconocidas() {
        assertFalse(service.estaVigente(null));
        assertFalse(service.estaVigente(""));
        assertFalse(service.estaVigente("no-existe"));
        service.registrarActividad("no-existe");
        service.cerrar(null, "X");
    }

    @Test
    @DisplayName("La depuración cierra las vencidas y borra las cerradas hace más de 7 días")
    void depuracion() {
        String vieja = service.crear(6, "web", null, null);
        String inactiva = service.crear(6, "web", null, null);
        String viva = service.crear(6, "web", null, null);
        service.cerrar(vieja, "CIERRE_MANUAL");
        em.flush();
        em.clear();
        SesionEntity s = repo.findById(vieja).orElseThrow();
        s.setFechaCierre(new Date(System.currentTimeMillis() - 8L * 24L * 60L * 60L * 1000L));
        repo.saveAndFlush(s);
        moverFechas(inactiva, new Date(System.currentTimeMillis() - 2L * 60L * 60L * 1000L), null);

        service.depurar();
        em.flush();
        em.clear();

        assertTrue(repo.findById(vieja).isEmpty());
        assertEquals("INACTIVIDAD", repo.findById(inactiva).orElseThrow().getMotivoCierre());
        assertEquals(1, repo.findById(viva).orElseThrow().getActiva());
    }
}
