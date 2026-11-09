package Api.Cocesna.Falla;

import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Falla.DTO.FallaDTO;
import Api.Cocesna.Falla.DTO.FallaEstadoDTO;
import Api.Cocesna.Falla.Entity.FallaEntity;
import Api.Cocesna.Falla.Repository.CategoriaFallaRepository;
import Api.Cocesna.Falla.Repository.FallaRepository;
import Api.Cocesna.Falla.Service.FallaService;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class FallaServiceTest {

    private FallaRepository repo;
    private UsuarioRepository usuarioRepo;
    private VehiculoRepository vehiculoRepo;
    private AsignacionvehiculoRepository asignacionRepo;
    private CloudinaryService cloudinary;
    private CategoriaFallaRepository categoriaRepo;
    private NotificacionService notificaciones;
    private FallaService service;

    private UsuarioEntity conductor;
    private UsuarioEntity admin;
    private UsuarioEntity tecnico;

    @BeforeEach
    void setUp() {
        repo = mock(FallaRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        asignacionRepo = mock(AsignacionvehiculoRepository.class);
        cloudinary = mock(CloudinaryService.class);
        categoriaRepo = mock(CategoriaFallaRepository.class);
        notificaciones = mock(NotificacionService.class);
        service = new FallaService(repo, usuarioRepo, vehiculoRepo, asignacionRepo, cloudinary, categoriaRepo, notificaciones);

        conductor = usuario(7, "Carlos", "Conductor", "Conductor");
        admin = usuario(1, "Ana", "Admin", "Administrador");
        tecnico = usuario(2, "Tina", "Tecnico", "Técnico de Mantenimiento");
        when(usuarioRepo.findByCorreoIgnoreCase("conductor@test.com")).thenReturn(Optional.of(conductor));
        when(usuarioRepo.findByCorreoIgnoreCase("admin@test.com")).thenReturn(Optional.of(admin));
        when(usuarioRepo.findByCorreoIgnoreCase("tecnico@test.com")).thenReturn(Optional.of(tecnico));
        when(vehiculoRepo.findById(1)).thenReturn(Optional.of(vehiculo(1, "P001")));
        when(vehiculoRepo.findById(2)).thenReturn(Optional.of(vehiculo(2, "P002")));
        when(vehiculoRepo.findById(3)).thenReturn(Optional.of(vehiculo(3, "P003")));
        when(repo.save(any(FallaEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static UsuarioEntity usuario(int id, String nombre, String apellido, String rol) {
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setNombre(nombre);
        u.setApellido(apellido);
        RolEntity r = new RolEntity();
        r.setNombrerol(rol);
        u.setRol(r);
        return u;
    }

    private static VehiculoEntity vehiculo(int id, String placa) {
        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(id);
        v.setPlaca(placa);
        return v;
    }

    private static AsignacionvehiculoEntity asignacion(UsuarioEntity u, VehiculoEntity v, String observaciones) {
        AsignacionvehiculoEntity a = new AsignacionvehiculoEntity();
        a.setUsuario(u);
        a.setVehiculo(v);
        a.setObservaciones(observaciones);
        return a;
    }

    private static FallaDTO dto(int vehiculo) {
        FallaDTO d = new FallaDTO();
        d.setFkVehiculo(vehiculo);
        d.setCategoria("frenos");
        d.setGravedad("alta");
        d.setDescripcion("  Los frenos hacen ruido  ");
        d.setKilometraje(1200.0);
        return d;
    }

    private void asignar(int idVehiculo, String observaciones) {
        List<AsignacionvehiculoEntity> actuales = new java.util.ArrayList<>();
        try {
            actuales.addAll(asignacionRepo.findByUsuarioId(7));
        } catch (Exception ignorada) { /* el mock devuelve lista vacía */ }
        actuales.add(asignacion(conductor, vehiculo(idVehiculo, "P00" + idVehiculo), observaciones));
        when(asignacionRepo.findByUsuarioId(7)).thenReturn(actuales);
    }

    private FallaEntity falla(int id, UsuarioEntity reporta, String estado) {
        FallaEntity f = new FallaEntity();
        f.setIdFalla(id);
        f.setVehiculo(vehiculo(1, "P001"));
        f.setUsuario(reporta);
        f.setCategoria("MOTOR");
        f.setGravedad("BAJA");
        f.setDescripcion("desc");
        f.setEstado(estado);
        f.setFechaReporte(LocalDateTime.now());
        return f;
    }

    // ------------------------------------------------------------------ crear

    @Test
    @DisplayName("El conductor reporta una falla de su vehículo vigente: queda pendiente y con datos normalizados")
    void conductorReportaFallaDeSuVehiculo() throws IOException {
        asignar(1, "CONDUCTOR_ACTUAL");

        FallaDTO resultado = service.crear(dto(1), null, "conductor@test.com");

        assertEquals("PENDIENTE", resultado.getEstado());
        assertEquals("FRENOS", resultado.getCategoria());
        assertEquals("ALTA", resultado.getGravedad());
        assertEquals("Los frenos hacen ruido", resultado.getDescripcion());
        assertEquals(7, resultado.getFkUsuario());
        assertEquals("P001", resultado.getPlacaVehiculo());
        assertNotNull(resultado.getFechaReporte());
    }

    @Test
    @DisplayName("Al reportar una falla se avisa a administradores y técnicos (bandeja + tiempo real)")
    void avisaAGestionAlReportar() throws IOException {
        asignar(1, "CONDUCTOR_ACTUAL");

        service.crear(dto(1), null, "conductor@test.com");

        org.mockito.ArgumentCaptor<String> titulo = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<String> mensaje = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(notificaciones).notificarGestion(eq(NotificacionService.TIPO_FALLA_NUEVA), titulo.capture(), mensaje.capture(),
                eq("/pages/reporteFallas.html"));
        assertTrue(titulo.getValue().contains("alta"));
        assertTrue(mensaje.getValue().contains("Carlos Conductor"));
        assertTrue(mensaje.getValue().contains("P001"));
    }

    @Test
    @DisplayName("Si no se puede guardar el reporte no se avisa a nadie")
    void noAvisaSiFallaElGuardado() {
        asignar(1, "CONDUCTOR_ACTUAL");
        when(repo.save(any(FallaEntity.class))).thenThrow(new RuntimeException("db"));

        assertThrows(RuntimeException.class, () -> service.crear(dto(1), null, "conductor@test.com"));

        verifyNoInteractions(notificaciones);
    }

    @Test
    @DisplayName("Un conductor no puede reportar fallas de un vehículo que no tiene asignado")
    void rechazaVehiculoAjeno() {
        asignar(1, "CONDUCTOR_ACTUAL");
        assertThrows(AccessDeniedException.class, () -> service.crear(dto(2), null, "conductor@test.com"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Las asignaciones de historial o de tickets de combustible no cuentan como vehículo vigente")
    void ignoraAsignacionesNoVigentes() {
        asignar(1, "HISTORIAL_VEHICULO");
        asignar(2, "TICKET_COMBUSTIBLE");
        assertThrows(AccessDeniedException.class, () -> service.crear(dto(1), null, "conductor@test.com"));
        assertThrows(AccessDeniedException.class, () -> service.crear(dto(2), null, "conductor@test.com"));
    }

    @Test
    @DisplayName("Una asignación sin observaciones sí cuenta como vigente")
    void asignacionSinObservacionesEsVigente() throws IOException {
        asignar(1, null);
        assertEquals("PENDIENTE", service.crear(dto(1), null, "conductor@test.com").getEstado());
    }

    @Test
    @DisplayName("El administrador puede reportar sobre cualquier vehículo")
    void administradorSinRestriccion() throws IOException {
        assertEquals("PENDIENTE", service.crear(dto(3), null, "admin@test.com").getEstado());
    }

    @Test
    @DisplayName("Categoría o gravedad fuera del catálogo se rechazan")
    void validaCatalogos() {
        asignar(1, "CONDUCTOR_ACTUAL");
        FallaDTO mala = dto(1);
        mala.setCategoria("XXX");
        assertThrows(IllegalArgumentException.class, () -> service.crear(mala, null, "conductor@test.com"));
        FallaDTO mala2 = dto(1);
        mala2.setGravedad("ENORME");
        assertThrows(IllegalArgumentException.class, () -> service.crear(mala2, null, "conductor@test.com"));
    }

    @Test
    @DisplayName("Un vehículo inexistente responde como recurso no encontrado")
    void vehiculoInexistente() {
        assertThrows(ResourceNotFoundException.class, () -> service.crear(dto(99), null, "conductor@test.com"));
    }

    @Test
    @DisplayName("Solo se aceptan imágenes en la foto adjunta")
    void rechazaArchivoQueNoEsImagen() {
        asignar(1, "CONDUCTOR_ACTUAL");
        MockMultipartFile pdf = new MockMultipartFile("foto", "x.pdf", "application/pdf", new byte[]{1, 2, 3});
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto(1), pdf, "conductor@test.com"));
        verifyNoInteractions(cloudinary);
    }

    @Test
    @DisplayName("Si falla el guardado se borra la foto ya subida a Cloudinary")
    void borraFotoSiFallaElGuardado() throws IOException {
        asignar(1, "CONDUCTOR_ACTUAL");
        when(cloudinary.uploadImage(any(), anyString())).thenReturn(Map.of("url", "https://x/f.jpg", "public_id", "fallas/abc"));
        when(repo.save(any(FallaEntity.class))).thenThrow(new RuntimeException("BD caída"));
        MockMultipartFile foto = new MockMultipartFile("foto", "f.jpg", "image/jpeg", new byte[]{1, 2, 3});

        assertThrows(RuntimeException.class, () -> service.crear(dto(1), foto, "conductor@test.com"));
        verify(cloudinary).deleteImage("fallas/abc");
    }

    // ------------------------------------------------------------- categorías

    @Test
    @DisplayName("Una categoría creada desde la web se acepta al reportar una falla")
    void aceptaCategoriaDelCatalogo() throws IOException {
        asignar(1, "CONDUCTOR_ACTUAL");
        when(categoriaRepo.existsByClave("SUSPENSION")).thenReturn(true);
        FallaDTO d = dto(1);
        d.setCategoria("suspension");
        assertEquals("SUSPENSION", service.crear(d, null, "conductor@test.com").getCategoria());
    }

    @Test
    @DisplayName("Crear una categoría genera la clave sin tildes y la guarda con el nombre escrito")
    void creaCategoria() {
        var creada = service.crearCategoria("  Suspensión   delantera ");
        assertEquals("SUSPENSION_DELANTERA", creada.getClave());
        assertEquals("Suspensión delantera", creada.getNombre());
        verify(categoriaRepo).save(any(Api.Cocesna.Falla.Entity.CategoriaFallaEntity.class));
    }

    @Test
    @DisplayName("No se permiten categorías repetidas, con nombre inválido o que choquen con las iniciales")
    void rechazaCategoriasInvalidas() {
        when(categoriaRepo.existsByClave("SUSPENSION")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.crearCategoria("Suspensión"));
        assertThrows(IllegalArgumentException.class, () -> service.crearCategoria("motor"));
        assertThrows(IllegalArgumentException.class, () -> service.crearCategoria("A"));
        assertThrows(IllegalArgumentException.class, () -> service.crearCategoria("   "));
        assertThrows(IllegalArgumentException.class, () -> service.crearCategoria("!!!"));
        assertThrows(IllegalArgumentException.class, () -> service.crearCategoria("x".repeat(51)));
        verify(categoriaRepo, never()).save(any());
    }

    @Test
    @DisplayName("Una categoría creada por el usuario sin fallas se puede eliminar")
    void eliminaCategoriaSinUso() {
        var entidad = new Api.Cocesna.Falla.Entity.CategoriaFallaEntity();
        entidad.setClave("SUSPENSION");
        entidad.setNombre("Suspensión");
        when(categoriaRepo.findByClave("SUSPENSION")).thenReturn(Optional.of(entidad));
        when(repo.countByCategoria("SUSPENSION")).thenReturn(0L);

        service.eliminarCategoria("suspension");

        verify(categoriaRepo).delete(entidad);
    }

    @Test
    @DisplayName("No se elimina una categoría que ya tiene fallas ni una inicial; una inexistente responde no encontrada")
    void noEliminaCategoriaEnUsoInicialOInexistente() {
        var entidad = new Api.Cocesna.Falla.Entity.CategoriaFallaEntity();
        entidad.setClave("SUSPENSION");
        entidad.setNombre("Suspensión");
        when(categoriaRepo.findByClave("SUSPENSION")).thenReturn(Optional.of(entidad));
        when(repo.countByCategoria("SUSPENSION")).thenReturn(3L);

        var enUso = assertThrows(IllegalArgumentException.class, () -> service.eliminarCategoria("SUSPENSION"));
        assertTrue(enUso.getMessage().contains("3 fallas"));
        assertThrows(IllegalArgumentException.class, () -> service.eliminarCategoria("MOTOR"));
        when(categoriaRepo.findByClave("FANTASMA")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.eliminarCategoria("fantasma"));
        verify(categoriaRepo, never()).delete(any());
    }

    @Test
    @DisplayName("La clave de una categoría larga se recorta a 30 caracteres")
    void claveLargaSeRecorta() {
        String clave = FallaService.claveDeCategoria("Sistema de refrigeración del motor principal");
        assertTrue(clave.length() <= 30);
        assertTrue(clave.startsWith("SISTEMA_DE_REFRIGERACION"));
        assertFalse(clave.endsWith("_"));
    }

    // ----------------------------------------------------------------- estado

    @Test
    @DisplayName("Pasar a revisión no exige nota y registra al responsable")
    void pasarARevision() {
        FallaEntity f = falla(10, conductor, "PENDIENTE");
        when(repo.findById(10)).thenReturn(Optional.of(f));
        FallaEstadoDTO body = new FallaEstadoDTO();
        body.setEstado("en_revision");

        FallaDTO resultado = service.cambiarEstado(10, body, "tecnico@test.com");

        assertEquals("EN_REVISION", resultado.getEstado());
        assertEquals(2, resultado.getFkResponsable());
        assertEquals("Tina Tecnico", resultado.getNombreResponsable());
        assertNotNull(resultado.getFechaActualizacion());
    }

    @Test
    @DisplayName("Al cambiar el estado se avisa al conductor que reportó la falla")
    void avisaAlConductorDelCambio() {
        FallaEntity f = falla(13, conductor, "PENDIENTE");
        when(repo.findById(13)).thenReturn(Optional.of(f));
        FallaEstadoDTO body = new FallaEstadoDTO();
        body.setEstado("EN_REVISION");

        service.cambiarEstado(13, body, "tecnico@test.com");

        org.mockito.ArgumentCaptor<String> mensaje = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(notificaciones).notificar(eq(conductor), eq(NotificacionService.TIPO_FALLA_ESTADO), anyString(), mensaje.capture(),
                eq("/pages/conductor/fallas.html"), isNull());
        assertTrue(mensaje.getValue().contains("En revisión"));
        assertTrue(mensaje.getValue().contains("P001"));
    }

    @Test
    @DisplayName("No se avisa si el estado y la nota no cambiaron, ni cuando el conductor cambia su propio reporte")
    void noAvisaSinCambioNiAUnoMismo() {
        FallaEntity sinCambio = falla(14, conductor, "EN_REVISION");
        when(repo.findById(14)).thenReturn(Optional.of(sinCambio));
        FallaEstadoDTO igual = new FallaEstadoDTO();
        igual.setEstado("EN_REVISION");
        service.cambiarEstado(14, igual, "tecnico@test.com");

        FallaEntity propia = falla(15, tecnico, "PENDIENTE");
        when(repo.findById(15)).thenReturn(Optional.of(propia));
        FallaEstadoDTO revision = new FallaEstadoDTO();
        revision.setEstado("EN_REVISION");
        service.cambiarEstado(15, revision, "tecnico@test.com");

        verifyNoInteractions(notificaciones);
    }

    @Test
    @DisplayName("Resolver o descartar exige una nota de resolución")
    void cerrarExigeNota() {
        FallaEntity f = falla(11, conductor, "EN_REVISION");
        when(repo.findById(11)).thenReturn(Optional.of(f));
        FallaEstadoDTO sinNota = new FallaEstadoDTO();
        sinNota.setEstado("RESUELTA");
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(11, sinNota, "tecnico@test.com"));

        FallaEstadoDTO conNota = new FallaEstadoDTO();
        conNota.setEstado("RESUELTA");
        conNota.setNotaResolucion("  Se cambió la pastilla  ");
        FallaDTO resultado = service.cambiarEstado(11, conNota, "tecnico@test.com");
        assertEquals("RESUELTA", resultado.getEstado());
        assertEquals("Se cambió la pastilla", resultado.getNotaResolucion());
    }

    @Test
    @DisplayName("Un estado inexistente se rechaza")
    void estadoInvalido() {
        when(repo.findById(12)).thenReturn(Optional.of(falla(12, conductor, "PENDIENTE")));
        FallaEstadoDTO body = new FallaEstadoDTO();
        body.setEstado("LOQUESEA");
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(12, body, "tecnico@test.com"));
    }

    // ---------------------------------------------------------------- lectura

    @Test
    @DisplayName("El conductor solo ve el detalle de sus propios reportes; admin y técnico ven todos")
    void detalleSegunQuienConsulta() {
        when(repo.findById(20)).thenReturn(Optional.of(falla(20, admin, "PENDIENTE")));
        when(repo.findById(21)).thenReturn(Optional.of(falla(21, conductor, "PENDIENTE")));

        assertThrows(AccessDeniedException.class, () -> service.buscarPorId(20, "conductor@test.com", false));
        assertEquals(21, service.buscarPorId(21, "conductor@test.com", false).getIdFalla());
        assertEquals(20, service.buscarPorId(20, "tecnico@test.com", true).getIdFalla());
        assertThrows(ResourceNotFoundException.class, () -> service.buscarPorId(404, "tecnico@test.com", true));
    }

    @Test
    @DisplayName("Mis reportes devuelve solo los del usuario de la sesión")
    void listarPropias() {
        when(repo.findByUsuarioId(7)).thenReturn(List.of(falla(30, conductor, "PENDIENTE"), falla(31, conductor, "RESUELTA")));
        assertEquals(2, service.listarPropias("conductor@test.com").size());
        verify(repo).findByUsuarioId(7);
    }

    @Test
    @DisplayName("Sesión de un usuario inexistente responde como recurso no encontrado")
    void usuarioInexistente() {
        when(usuarioRepo.findByCorreoIgnoreCase("fantasma@test.com")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.listarPropias("fantasma@test.com"));
    }
}
