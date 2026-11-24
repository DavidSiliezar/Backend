package Api.Cocesna.Vale;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vale.DTO.ResolverValeDTO;
import Api.Cocesna.Vale.DTO.SolicitudValeDTO;
import Api.Cocesna.Vale.DTO.SolicitudValeVistaDTO;
import Api.Cocesna.Vale.DTO.ValeLineaDTO;
import Api.Cocesna.Vale.Entity.SolicitudValeEntity;
import Api.Cocesna.Vale.Repository.SolicitudValeRepository;
import Api.Cocesna.Vale.Service.ValeService;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ValeServiceTest {

    private static final String FIRMA = "data:image/png;base64,aGVsbG8=";

    private SolicitudValeRepository repo;
    private UsuarioRepository usuarioRepo;
    private VehiculoRepository vehiculoRepo;
    private NotificacionService notificaciones;
    private CloudinaryService cloudinary;
    private ValeService service;

    private UsuarioEntity tecnico;
    private UsuarioEntity clarita;
    private UsuarioEntity otro;

    @BeforeEach
    void preparar() throws Exception {
        repo = mock(SolicitudValeRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        notificaciones = mock(NotificacionService.class);
        cloudinary = mock(CloudinaryService.class);
        service = new ValeService(repo, usuarioRepo, vehiculoRepo, notificaciones, cloudinary);

        tecnico = usuario(1, "Tecnico");
        clarita = usuario(2, "Clarita");
        otro = usuario(3, "Otro");
        when(usuarioRepo.findByCorreoIgnoreCase("tec@x.com")).thenReturn(Optional.of(tecnico));
        when(usuarioRepo.findByCorreoIgnoreCase("clarita@x.com")).thenReturn(Optional.of(clarita));
        when(usuarioRepo.findById(3)).thenReturn(Optional.of(otro));
        when(vehiculoRepo.findById(10)).thenReturn(Optional.of(vehiculo(10, "MI-1079")));
        when(vehiculoRepo.findById(11)).thenReturn(Optional.of(vehiculo(11, "MI-1212")));
        when(repo.save(any(SolicitudValeEntity.class))).thenAnswer(i -> {
            SolicitudValeEntity s = i.getArgument(0);
            if (s.getIdSolicitudVale() == null) s.setIdSolicitudVale(77);
            return s;
        });
        when(cloudinary.uploadBytes(any(), anyString())).thenReturn("https://img/firma.png");
    }

    @Test
    void sumaVariasDenominacionesPorPlacaYElTotalGeneral() {
        // 2 de 10 + 1 de 5 = 25 ; 1 de 20 = 20 ; total general 45
        SolicitudValeVistaDTO r = service.crear(solicitud(linea(10, 1, 2, 0), linea(11, 0, 0, 1)), "tec@x.com");

        assertEquals(0, new BigDecimal("45.00").compareTo(r.getTotal()));
        assertEquals(2, r.getLineas().size());
        assertEquals(0, new BigDecimal("25.00").compareTo(r.getLineas().get(0).getTotal()));
        assertEquals(0, new BigDecimal("20.00").compareTo(r.getLineas().get(1).getTotal()));
        assertEquals("MI-1079", r.getLineas().get(0).getPlaca());
        assertEquals(SolicitudValeEntity.PENDIENTE, r.getEstado());
        verify(notificaciones).notificarGestion(eq(ValeService.TIPO_SOLICITUD_VALE), anyString(), anyString(), eq(ValeService.URL_GESTION));
    }

    @Test
    void laGestionRegistraLaSolicitudANombreDeQuienPidioLosVales() {
        clarita.setInterfaces("solicitudes,solicitudes_editar");
        SolicitudValeDTO dto = solicitud(linea(10, 1, 0, 0));
        dto.setIdSolicitante(3);   // "Otro" (por ejemplo Edwin) fue quien los pidio
        SolicitudValeVistaDTO r = service.crear(dto, "clarita@x.com");
        assertEquals(3, r.getIdSolicitante());
        assertTrue(r.getSolicitante().contains("Otro"));
    }

    @Test
    void sinPermisoDeGestionNoSeRegistraANombreDeOtro() {
        SolicitudValeDTO dto = solicitud(linea(10, 1, 0, 0));
        dto.setIdSolicitante(3);
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto, "tec@x.com"));
        verify(repo, never()).save(any());
    }

    @Test
    void sinIndicarSolicitanteQuedaQuienRegistra() {
        SolicitudValeVistaDTO r = service.crear(solicitud(linea(10, 1, 0, 0)), "tec@x.com");
        assertEquals(1, r.getIdSolicitante());
        SolicitudValeDTO conMismo = solicitud(linea(10, 1, 0, 0));
        conMismo.setIdSolicitante(1);
        assertEquals(1, service.crear(conMismo, "tec@x.com").getIdSolicitante());
    }

    @Test
    void rechazaUnaPlacaSinVales() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.crear(solicitud(linea(10, 0, 0, 0)), "tec@x.com"));
        assertTrue(e.getMessage().contains("MI-1079"));
        verify(repo, never()).save(any());
    }

    @Test
    void rechazaCantidadesNegativas() {
        assertThrows(IllegalArgumentException.class, () -> service.crear(solicitud(linea(10, -1, 3, 0)), "tec@x.com"));
        verify(repo, never()).save(any());
    }

    @Test
    void rechazaPlacaRepetida() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.crear(solicitud(linea(10, 1, 0, 0), linea(10, 0, 1, 0)), "tec@x.com"));
        assertTrue(e.getMessage().contains("repetida"));
    }

    @Test
    void rechazaUnTotalDeLineaQueNoEsLaSumaExacta() {
        ValeLineaDTO l = linea(10, 1, 2, 0); // 25
        l.setTotal(new BigDecimal("30.00"));
        assertThrows(IllegalArgumentException.class, () -> service.crear(solicitud(l), "tec@x.com"));
    }

    @Test
    void rechazaUnTotalGeneralQueNoCoincide() {
        SolicitudValeDTO dto = solicitud(linea(10, 1, 2, 0)); // 25
        dto.setTotal(new BigDecimal("20.00"));
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto, "tec@x.com"));
    }

    @Test
    void aceptaUnTotalQueCoincideConLaSuma() {
        SolicitudValeDTO dto = solicitud(linea(10, 1, 2, 0));
        dto.setTotal(new BigDecimal("25"));
        assertEquals(0, new BigDecimal("25.00").compareTo(service.crear(dto, "tec@x.com").getTotal()));
    }

    @Test
    void rechazaUnVehiculoQueNoExiste() {
        assertThrows(Api.Cocesna.Exception.ResourceNotFoundException.class,
                () -> service.crear(solicitud(linea(99, 1, 0, 0)), "tec@x.com"));
    }

    @Test
    void aprobarExigeFirma() {
        SolicitudValeEntity s = pendiente();
        when(repo.findById(77)).thenReturn(Optional.of(s));
        ResolverValeDTO dto = new ResolverValeDTO();
        assertThrows(IllegalArgumentException.class, () -> service.aprobar(77, dto, "clarita@x.com"));
        assertEquals(SolicitudValeEntity.PENDIENTE, s.getEstado());
    }

    @Test
    void aprobarGuardaFirmaYQuedaParaQuienLoSolicito() {
        SolicitudValeEntity s = pendiente();
        when(repo.findById(77)).thenReturn(Optional.of(s));
        ResolverValeDTO dto = new ResolverValeDTO();
        dto.setFirmaBase64(FIRMA);

        SolicitudValeVistaDTO r = service.aprobar(77, dto, "clarita@x.com");

        assertEquals(SolicitudValeEntity.APROBADA, r.getEstado());
        assertEquals("https://img/firma.png", r.getFirmaUrl());
        assertNull(r.getIdUsuarioEntrega());
        assertEquals(clarita, s.getResolvio());
        verify(notificaciones, times(1)).notificar(any(), eq(ValeService.TIPO_VALE_RESUELTO), anyString(), anyString(), anyString(), any());
    }

    @Test
    void aprobarPermiteQueLoRecibaOtraPersonaYLaAvisa() {
        SolicitudValeEntity s = pendiente();
        when(repo.findById(77)).thenReturn(Optional.of(s));
        ResolverValeDTO dto = new ResolverValeDTO();
        dto.setFirmaBase64(FIRMA);
        dto.setIdUsuarioEntrega(3);

        SolicitudValeVistaDTO r = service.aprobar(77, dto, "clarita@x.com");

        assertEquals(3, r.getIdUsuarioEntrega());
        verify(notificaciones).notificar(eq(tecnico), eq(ValeService.TIPO_VALE_RESUELTO), anyString(), anyString(), anyString(), any());
        verify(notificaciones).notificar(eq(otro), eq(ValeService.TIPO_VALE_RESUELTO), anyString(), anyString(), anyString(), any());
    }

    @Test
    void noSePuedeResolverDosVeces() {
        SolicitudValeEntity s = pendiente();
        s.setEstado(SolicitudValeEntity.APROBADA);
        when(repo.findById(77)).thenReturn(Optional.of(s));
        assertThrows(IllegalArgumentException.class, () -> service.rechazar(77, new ResolverValeDTO(), "clarita@x.com"));
    }

    @Test
    void rechazarGuardaLaRespuestaYAvisaAlSolicitante() {
        SolicitudValeEntity s = pendiente();
        when(repo.findById(77)).thenReturn(Optional.of(s));
        ResolverValeDTO dto = new ResolverValeDTO();
        dto.setRespuesta("  Sin presupuesto  ");

        SolicitudValeVistaDTO r = service.rechazar(77, dto, "clarita@x.com");

        assertEquals(SolicitudValeEntity.RECHAZADA, r.getEstado());
        assertEquals("Sin presupuesto", r.getRespuesta());
        verify(notificaciones).notificar(eq(tecnico), eq(ValeService.TIPO_VALE_RESUELTO), anyString(), anyString(), anyString(), any());
    }

    @Test
    void estadoInvalidoEnElFiltroSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> service.listar("Nada"));
        when(repo.listar(null)).thenReturn(List.of());
        assertTrue(service.listar("todas").isEmpty());
    }

    // ------------------------------------------------------------------ ayudas

    private SolicitudValeEntity pendiente() {
        service.crear(solicitud(linea(10, 1, 2, 0)), "tec@x.com");
        org.mockito.ArgumentCaptor<SolicitudValeEntity> c = org.mockito.ArgumentCaptor.forClass(SolicitudValeEntity.class);
        verify(repo).save(c.capture());
        reset(notificaciones);
        return c.getValue();
    }

    private static SolicitudValeDTO solicitud(ValeLineaDTO... lineas) {
        SolicitudValeDTO d = new SolicitudValeDTO();
        d.setLineas(List.of(lineas));
        return d;
    }

    private static ValeLineaDTO linea(int idVehiculo, int v5, int v10, int v20) {
        ValeLineaDTO l = new ValeLineaDTO();
        l.setIdVehiculo(idVehiculo);
        l.setVales5(v5);
        l.setVales10(v10);
        l.setVales20(v20);
        return l;
    }

    private static UsuarioEntity usuario(int id, String nombre) {
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setNombre(nombre);
        u.setApellido("Prueba");
        return u;
    }

    private static VehiculoEntity vehiculo(int id, String placa) {
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(id);
        v.setPlaca(placa);
        return v;
    }
}
