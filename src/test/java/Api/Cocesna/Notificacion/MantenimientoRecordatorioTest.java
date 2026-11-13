package Api.Cocesna.Notificacion;

import Api.Cocesna.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import Api.Cocesna.Marca.Entity.MarcaEntity;
import Api.Cocesna.Modelo.Entity.ModeloEntity;
import Api.Cocesna.Notificacion.DTO.RecordatorioConfigDTO;
import Api.Cocesna.Notificacion.Entity.NotificacionEntity;
import Api.Cocesna.Notificacion.Service.RecordatorioConfigService;
import Api.Cocesna.Notificacion.Repository.NotificacionRepository;
import Api.Cocesna.Notificacion.Service.MantenimientoRecordatorioService;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Notificacion.Service.PushService;
import Api.Cocesna.Prioridadmantenimiento.Entity.PrioridadmantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Taller.Entity.TallerEntity;
import Api.Cocesna.Tipo.Entity.TipoEntity;
import Api.Cocesna.Tipomantenimiento.Entity.TipomantenimientoEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({MantenimientoRecordatorioService.class, NotificacionService.class, PushService.class, RecordatorioConfigService.class})
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class MantenimientoRecordatorioTest {

    /** El servicio de avisos emite una señal WebSocket; en esta prueba de repositorio no hay broker. */
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    org.springframework.messaging.simp.SimpMessagingTemplate mensajeria;

    @Autowired TestEntityManager em;
    @Autowired MantenimientoRecordatorioService servicio;
    @Autowired RecordatorioConfigService configuracion;
    @Autowired NotificacionRepository notificaciones;

    private static final LocalDate HOY = LocalDate.of(2026, 11, 10);

    private VehiculoEntity vehiculo;
    private UsuarioEntity conductor;
    private EstadomantenimientoEntity programado;
    private EstadomantenimientoEntity enProceso;
    private TallerEntity taller;
    private PrioridadmantenimientoEntity prioridad;
    private TipomantenimientoEntity tipo;
    private RolEntity rolTecnico;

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

        rolTecnico = new RolEntity();
        rolTecnico.setNombrerol("Técnico de Mantenimiento");
        em.persist(rolTecnico);
        conductor = usuario("cond@test.com", "C1", "00000000-1", "7000-0001");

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
        u.setRol(rolTecnico);
        return em.persist(u);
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

    private static LocalDateTime a(LocalDate dia, int hora, int minuto) {
        return dia.atTime(hora, minuto);
    }

    private RegistromantenimientoEntity mantenimiento(LocalDate fecha, String hora, String recordatorios) {
        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        r.setFechaentrada(Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant()));
        r.setEstadoMantenimiento(programado);
        r.setPrioridad(prioridad);
        r.setVehiculo(vehiculo);
        r.setTaller(taller);
        r.setTipoMantenimiento(tipo);
        r.setHoraProgramada(hora);
        r.setRecordatorios(recordatorios);
        em.persist(r);
        em.flush();
        em.clear();
        return r;
    }

    private void config(String... avisos) {
        RecordatorioConfigDTO dto = new RecordatorioConfigDTO();
        dto.setMantenimientoAvisos(List.of(avisos));
        configuracion.guardar(dto, null);
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("Por defecto avisa 90 días, 7 días, 24 h y 1 h antes de la cita (08:00 si no hay hora), y no en otros momentos")
    void avisaEnLosMomentosPorDefecto() {
        LocalDate cita = HOY.plusDays(100);
        Object[][] casos = {
                {cita.minusDays(90), 8, 5, "TRIMESTRE"},
                {cita.minusDays(7), 8, 10, "SEMANA"},
                {cita.minusDays(1), 8, 1, "DIA"},
                {cita, 7, 5, "HORA"},
        };
        for (Object[] c : casos) {
            notificaciones.deleteAll();
            em.flush();
            em.clear();
            em.getEntityManager().createQuery("DELETE FROM RegistromantenimientoEntity").executeUpdate();
            RegistromantenimientoEntity r = mantenimiento(cita, null, null);
            assertEquals(1, servicio.procesar(a((LocalDate) c[0], (int) c[1], (int) c[2])), "debe avisar: " + c[3]);
            assertTrue(todas().get(0).getClaveUnica().startsWith("MANT-" + r.getIdRegistromantenimiento() + "-" + c[3] + "-"), "clave " + c[3]);
            assertEquals("MANTENIMIENTO_RECORDATORIO", todas().get(0).getTipo());
        }
        notificaciones.deleteAll();
        assertEquals(0, servicio.procesar(a(cita.minusDays(40), 12, 0)), "otros días no generan aviso");
        assertEquals(0, servicio.procesar(a(cita.minusDays(7).plusDays(2), 8, 5)), "un aviso atrasado más del margen no se envía");
        assertEquals(0, servicio.procesar(a(cita, 8, 30)), "ya pasó la hora de la cita");
    }

    @Test
    @DisplayName("Es idempotente: no repite el mismo recordatorio aunque el proceso corra varias veces")
    void noRepite() {
        mantenimiento(HOY.plusDays(10), null, null);
        LocalDateTime ahora = a(HOY.plusDays(3), 8, 5); // 7 días antes
        assertEquals(1, servicio.procesar(ahora));
        assertEquals(0, servicio.procesar(ahora));
        assertEquals(0, servicio.procesar(ahora.plusMinutes(10)));
        assertEquals(1, todas().size());
        // al día siguiente toca el de 24 h; el de 7 días no vuelve
        assertEquals(1, servicio.procesar(a(HOY.plusDays(9), 8, 5)));
        assertEquals(2, todas().size());
    }

    @Test
    @DisplayName("Cada mantenimiento puede traer sus propios recordatorios, y NINGUNO los desactiva")
    void recordatoriosPorMantenimiento() {
        LocalDate cita = HOY.plusDays(30);
        mantenimiento(cita, null, "HORA");
        assertEquals(0, servicio.procesar(a(cita.minusDays(7), 8, 5)), "SEMANA no está elegida");
        assertEquals(0, servicio.procesar(a(cita.minusDays(1), 8, 5)), "DIA no está elegido");
        assertEquals(1, servicio.procesar(a(cita, 7, 5)), "HORA sí");

        notificaciones.deleteAll();
        em.getEntityManager().createQuery("DELETE FROM RegistromantenimientoEntity").executeUpdate();
        mantenimiento(cita, null, "NINGUNO");
        assertEquals(0, servicio.procesar(a(cita.minusDays(7), 8, 5)));
        assertEquals(0, servicio.procesar(a(cita, 7, 5)));
    }

    @Test
    @DisplayName("Los recordatorios predeterminados se editan en la configuración y aplican a los mantenimientos sin los suyos")
    void configuracionGlobal() {
        config("DIA");
        LocalDate cita = HOY.plusDays(30);
        mantenimiento(cita, null, null);
        assertEquals(0, servicio.procesar(a(cita.minusDays(7), 8, 5)));
        assertEquals(1, servicio.procesar(a(cita.minusDays(1), 8, 5)));

        config("TODAS");
        assertEquals(List.of("SEMESTRE", "CUATRIMESTRE", "TRIMESTRE", "MES", "SEMANA", "DIA", "HORA"), configuracion.obtener().getMantenimientoAvisos());
        config();
        assertTrue(configuracion.obtener().getMantenimientoAvisos().isEmpty());
        assertEquals(0, servicio.procesar(a(cita, 7, 5)), "sin avisos activos no se envía nada");
    }

    @Test
    @DisplayName("Con hora indicada, los avisos de 24 h y 1 h se calculan sobre esa hora")
    void conHora() {
        LocalDate cita = HOY.plusDays(30);
        RegistromantenimientoEntity r = mantenimiento(cita, "14:30", null);
        assertEquals(0, servicio.procesar(a(cita, 8, 5)), "a las 08:05 aún falta mucho para las 14:30");
        assertEquals(1, servicio.procesar(a(cita, 13, 35)), "1 h antes de las 14:30");
        NotificacionEntity n = todas().get(0);
        assertTrue(n.getMensaje().contains("14:30"));
        assertTrue(n.getMensaje().contains("1 hora"));
        assertEquals(0, servicio.procesar(a(cita, 14, 45)), "ya pasó la hora de la cita");
        assertNotNull(r.getIdRegistromantenimiento());
    }

    @Test
    @DisplayName("El responsable del mantenimiento también recibe los recordatorios, pero no el aviso al programar")
    void responsableRecibeRecordatorios() {
        RolEntity rolAdmin = new RolEntity();
        rolAdmin.setNombrerol("Administrador");
        em.persist(rolAdmin);
        UsuarioEntity responsable = usuario("resp@test.com", "R1", "00000000-9", "7000-0009");
        responsable.setRol(rolAdmin);
        em.flush();
        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        LocalDate cita = HOY.plusDays(30);
        r.setFechaentrada(Date.from(cita.atStartOfDay(ZoneId.systemDefault()).toInstant()));
        r.setEstadoMantenimiento(programado);
        r.setPrioridad(prioridad);
        r.setVehiculo(vehiculo);
        r.setTaller(taller);
        r.setTipoMantenimiento(tipo);
        r.setResponsable(responsable);
        em.persist(r);
        em.flush();
        em.clear();

        assertEquals(1, servicio.notificarProgramacion(r.getIdRegistromantenimiento()), "al programar solo los técnicos");
        assertEquals(2, servicio.procesar(a(cita.minusDays(1), 8, 5)), "en el recordatorio, técnicos y responsable");
    }

    @Test
    @DisplayName("Si pasó la fecha y sigue programado, avisa una sola vez como vencido")
    void vencido() {
        mantenimiento(HOY.minusDays(2), programado);
        assertEquals(1, servicio.procesar(a(HOY, 9, 0)));
        assertEquals("MANTENIMIENTO_VENCIDO", todas().get(0).getTipo());
        assertEquals(0, servicio.procesar(a(HOY.plusDays(1), 9, 0)));
    }

    @Test
    @DisplayName("Solo los mantenimientos en estado Programado generan avisos")
    void soloProgramados() {
        mantenimiento(HOY.plusDays(1), enProceso);
        assertEquals(0, servicio.procesar(a(HOY, 8, 5)));
        assertTrue(todas().isEmpty());
    }

    @Test
    @DisplayName("Las listas de recordatorios se validan y normalizan")
    void normalizacion() {
        assertNull(RecordatorioConfigService.normalizarAvisosDeMantenimiento(null));
        assertNull(RecordatorioConfigService.normalizarAvisosDeMantenimiento("  "));
        assertEquals("SEMANA,HORA", RecordatorioConfigService.normalizarAvisosDeMantenimiento("hora, semana"));
        assertEquals("SEMESTRE,CUATRIMESTRE,TRIMESTRE,MES,SEMANA,DIA,HORA", RecordatorioConfigService.normalizarAvisosDeMantenimiento("todas"));
        assertEquals("CUATRIMESTRE,SEMANA", RecordatorioConfigService.normalizarAvisosDeMantenimiento("semana, cuatrimestre"));
        assertEquals("NINGUNO", RecordatorioConfigService.normalizarAvisosDeMantenimiento("ninguno"));
        assertThrows(IllegalArgumentException.class, () -> RecordatorioConfigService.normalizarAvisosDeMantenimiento("SEMANA,YA"));
    }

    @Test
    @DisplayName("Avisa a todos los técnicos activos (sin importar el vehículo), no a cuentas desactivadas ni a administradores")
    void destinatarios() {
        usuario("cond2@test.com", "C2", "00000000-2", "7000-0002");
        UsuarioEntity baja = usuario("baja@test.com", "C4", "00000000-4", "7000-0004");
        baja.setActivo(0);
        RolEntity rolAdmin = new RolEntity();
        rolAdmin.setNombrerol("Administrador");
        em.persist(rolAdmin);
        UsuarioEntity admin = usuario("admin@test.com", "A1", "00000000-5", "7000-0005");
        admin.setRol(rolAdmin);
        em.flush();

        mantenimiento(HOY.plusDays(1), programado);
        assertEquals(2, servicio.procesar(a(HOY, 8, 5)));
        List<String> destinos = todas().stream().map(n -> n.getUsuario().getCorreo()).sorted().toList();
        assertEquals(List.of("cond2@test.com", "cond@test.com"), destinos);
    }

    @Test
    @DisplayName("Los avisos mensual y semestral se envían 30 y 180 días antes de la cita")
    void periodicidadMensualYSemestral() {
        LocalDate cita = HOY.plusDays(200);
        mantenimiento(cita, null, "SEMESTRE,MES");
        assertEquals(0, servicio.procesar(a(cita.minusDays(181), 8, 5)));
        assertEquals(1, servicio.procesar(a(cita.minusDays(180), 8, 5)), "semestral");
        assertEquals(0, servicio.procesar(a(cita.minusDays(90), 8, 5)), "el trimestral no está elegido");
        assertEquals(1, servicio.procesar(a(cita.minusDays(30), 8, 5)), "mensual");
        List<String> titulos = todas().stream().map(NotificacionEntity::getTitulo).sorted().toList();
        assertTrue(titulos.get(0).contains("1 mes") || titulos.get(1).contains("1 mes"));
        assertTrue(titulos.stream().anyMatch(t -> t.contains("6 meses")));
    }

    @Test
    @DisplayName("El aviso cuatrimestral se envía 120 días (4 meses) antes de la cita y no es de los predeterminados")
    void periodicidadCuatrimestral() {
        assertFalse(RecordatorioConfigService.AVISOS_PREDETERMINADOS.contains("CUATRIMESTRE"));
        LocalDate cita = HOY.plusDays(150);
        mantenimiento(cita, null, "CUATRIMESTRE");
        assertEquals(0, servicio.procesar(a(cita.minusDays(121), 8, 5)));
        assertEquals(1, servicio.procesar(a(cita.minusDays(120), 8, 5)), "cuatrimestral");
        assertTrue(todas().stream().anyMatch(n -> n.getTitulo().contains("4 meses")));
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
        assertEquals("/pages/conductor/mantenimiento.html", n.getUrl());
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
