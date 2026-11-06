package ApiFleetManager.FleetManager.Notificacion;

import ApiFleetManager.FleetManager.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import ApiFleetManager.FleetManager.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import ApiFleetManager.FleetManager.Marca.Entity.MarcaEntity;
import ApiFleetManager.FleetManager.Modelo.Entity.ModeloEntity;
import ApiFleetManager.FleetManager.Notificacion.Entity.NotificacionEntity;
import ApiFleetManager.FleetManager.Notificacion.Repository.NotificacionRepository;
import ApiFleetManager.FleetManager.Notificacion.Service.MantenimientoRecordatorioService;
import ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService;
import ApiFleetManager.FleetManager.Notificacion.Service.PushService;
import ApiFleetManager.FleetManager.Prioridadmantenimiento.Entity.PrioridadmantenimientoEntity;
import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Taller.Entity.TallerEntity;
import ApiFleetManager.FleetManager.Tipo.Entity.TipoEntity;
import ApiFleetManager.FleetManager.Tipomantenimiento.Entity.TipomantenimientoEntity;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({MantenimientoRecordatorioService.class, NotificacionService.class, PushService.class})
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class MantenimientoRecordatorioTest {

    @Autowired TestEntityManager em;
    @Autowired MantenimientoRecordatorioService servicio;
    @Autowired NotificacionRepository notificaciones;

    private static final LocalDate HOY = LocalDate.of(2026, 11, 10);

    private VehiculoEntity vehiculo;
    private UsuarioEntity conductor;
    private EstadomantenimientoEntity programado;
    private EstadomantenimientoEntity enProceso;
    private TallerEntity taller;
    private PrioridadmantenimientoEntity prioridad;
    private TipomantenimientoEntity tipo;
    private RolEntity rolConductor;

    @BeforeEach
    void sembrar() {
        MarcaEntity marca = new MarcaEntity();
        marca.setNombremarca("Toyota");
        em.persist(marca);
        ModeloEntity modelo = new ModeloEntity();
        modelo.setNombremodelo("Hilux");
        modelo.setMarca(marca);
        em.persist(modelo);
        TipoEntity t = new TipoEntity();
        t.setNombretipo("Pickup");
        t.setModelo(modelo);
        em.persist(t);
        vehiculo = new VehiculoEntity();
        vehiculo.setPlaca("P123-456");
        vehiculo.setAnio(2022);
        vehiculo.setKilometraje(1000.0);
        vehiculo.setNumerovin("VIN00000000000001");
        vehiculo.setEstado("Operativo");
        vehiculo.setTipo(t);
        em.persist(vehiculo);

        rolConductor = new RolEntity();
        rolConductor.setNombrerol("Conductor");
        em.persist(rolConductor);
        conductor = usuario("cond@test.com", "C1", "00000000-1", "7000-0001");
        asignar(conductor, "CONDUCTOR_ACTUAL");

        programado = estado("Programado");
        enProceso = estado("En Proceso");
        taller = new TallerEntity();
        taller.setNombretaller("Taller Central");
        taller.setDireccion("Dir");
        taller.setResponsable("Resp");
        taller.setTelefonotaller("2222-3333");
        em.persist(taller);
        prioridad = new PrioridadmantenimientoEntity();
        prioridad.setNombreprioridad("Alta");
        em.persist(prioridad);
        tipo = new TipomantenimientoEntity();
        tipo.setNombretipom("Preventivo");
        em.persist(tipo);
        em.flush();
    }

    private UsuarioEntity usuario(String correo, String carnet, String dui, String tel) {
        UsuarioEntity u = new UsuarioEntity();
        u.setNombre("Nombre");
        u.setApellido("Apellido");
        u.setCarnet(carnet);
        u.setDui(dui);
        u.setTelefono(tel);
        u.setCorreo(correo);
        u.setPasswordhash("x");
        u.setRol(rolConductor);
        return em.persist(u);
    }

    private void asignar(UsuarioEntity u, String observaciones) {
        AsignacionvehiculoEntity a = new AsignacionvehiculoEntity();
        a.setUsuario(u);
        a.setVehiculo(vehiculo);
        a.setFechaasignacion(new Date());
        a.setObservaciones(observaciones);
        em.persist(a);
    }

    private EstadomantenimientoEntity estado(String nombre) {
        EstadomantenimientoEntity e = new EstadomantenimientoEntity();
        e.setNombreestado(nombre);
        return em.persist(e);
    }

    private RegistromantenimientoEntity mantenimiento(LocalDate fecha, EstadomantenimientoEntity estado) {
        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        r.setFechaentrada(Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant()));
        r.setEstadoMantenimiento(estado);
        r.setPrioridad(prioridad);
        r.setVehiculo(vehiculo);
        r.setTaller(taller);
        r.setTipoMantenimiento(tipo);
        em.persist(r);
        em.flush();
        em.clear();
        return r;
    }

    private List<NotificacionEntity> todas() {
        return notificaciones.findAll();
    }

    @Test
    @DisplayName("Avisa a los 7, 3, 1 y 0 días, y no en otros días")
    void avisaEnLosDiasConfigurados() {
        for (int dias : new int[]{7, 3, 1, 0}) {
            notificaciones.deleteAll();
            em.flush();
            em.clear();
            mantenimiento(HOY.plusDays(dias), programado);
            assertEquals(1, servicio.procesar(HOY), "debe avisar a " + dias + " días");
            assertTrue(todas().get(0).getClaveUnica().contains("-d" + dias + "-"));
            em.getEntityManager().createQuery("DELETE FROM RegistromantenimientoEntity").executeUpdate();
        }
        notificaciones.deleteAll();
        for (int dias : new int[]{6, 5, 4, 2}) {
            mantenimiento(HOY.plusDays(dias), programado);
        }
        assertEquals(0, servicio.procesar(HOY), "días intermedios no generan aviso");
    }

    @Test
    @DisplayName("Es idempotente: no repite el mismo recordatorio aunque el proceso corra varias veces")
    void noRepite() {
        mantenimiento(HOY.plusDays(3), programado);
        assertEquals(1, servicio.procesar(HOY));
        assertEquals(0, servicio.procesar(HOY));
        assertEquals(0, servicio.procesar(HOY));
        assertEquals(1, todas().size());
        // al día siguiente toca el aviso de 1 día... el de 3 días no vuelve
        assertEquals(0, servicio.procesar(HOY.plusDays(1)), "a 2 días no hay aviso");
        assertEquals(1, servicio.procesar(HOY.plusDays(2)), "a 1 día sí");
        assertEquals(2, todas().size());
    }

    @Test
    @DisplayName("Si pasó la fecha y sigue programado, avisa una sola vez como vencido")
    void vencido() {
        mantenimiento(HOY.minusDays(2), programado);
        assertEquals(1, servicio.procesar(HOY));
        assertEquals("MANTENIMIENTO_VENCIDO", todas().get(0).getTipo());
        assertEquals(0, servicio.procesar(HOY.plusDays(1)));
    }

    @Test
    @DisplayName("Solo los mantenimientos en estado Programado generan avisos")
    void soloProgramados() {
        mantenimiento(HOY.plusDays(1), enProceso);
        assertEquals(0, servicio.procesar(HOY));
        assertTrue(todas().isEmpty());
    }

    @Test
    @DisplayName("Avisa a todos los conductores asignados, excepto históricos y cuentas desactivadas")
    void destinatarios() {
        UsuarioEntity segundo = usuario("cond2@test.com", "C2", "00000000-2", "7000-0002");
        asignar(segundo, null);
        UsuarioEntity historico = usuario("viejo@test.com", "C3", "00000000-3", "7000-0003");
        asignar(historico, "HISTORIAL_VEHICULO");
        UsuarioEntity baja = usuario("baja@test.com", "C4", "00000000-4", "7000-0004");
        baja.setActivo(0);
        asignar(baja, "CONDUCTOR_ACTUAL");
        em.flush();

        mantenimiento(HOY.plusDays(1), programado);
        assertEquals(2, servicio.procesar(HOY));
        List<String> destinos = todas().stream().map(n -> n.getUsuario().getCorreo()).sorted().toList();
        assertEquals(List.of("cond2@test.com", "cond@test.com"), destinos);
    }

    @Test
    @DisplayName("Al programar se avisa de inmediato a los conductores, una vez por fecha")
    void avisoAlProgramar() {
        RegistromantenimientoEntity r = mantenimiento(HOY.plusDays(20), programado);
        assertEquals(1, servicio.notificarProgramacion(r.getIdRegistromantenimiento()));
        NotificacionEntity n = todas().get(0);
        assertEquals("MANTENIMIENTO_PROGRAMADO", n.getTipo());
        assertTrue(n.getMensaje().contains("P123-456"));
        assertTrue(n.getMensaje().contains("preventivo"));
        assertEquals("/pages/conductor/vehiculo.html", n.getUrl());
        // editar sin cambiar la fecha no vuelve a avisar
        assertEquals(0, servicio.notificarProgramacion(r.getIdRegistromantenimiento()));
    }

    @Test
    @DisplayName("Un mantenimiento que ya no está Programado no genera aviso de programación")
    void noProgramadoNoAvisa() {
        RegistromantenimientoEntity r = mantenimiento(HOY.plusDays(2), enProceso);
        assertEquals(0, servicio.notificarProgramacion(r.getIdRegistromantenimiento()));
    }
}
