package Api.Cocesna.Registromantenimiento;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import Api.Cocesna.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import Api.Cocesna.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Registromantenimiento.Service.RegistromantenimientoService;
import Api.Cocesna.Registromantenimiento.Service.ReporteMantenimientoService;
import Api.Cocesna.Tipomantenimiento.Entity.TipomantenimientoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ReporteMantenimientoServiceTest {

    private RegistromantenimientoRepository repo;
    private DetallemantenimientoRepository detalleRepo;
    private CloudinaryService cloudinary;
    private RegistromantenimientoService registroService;
    private ReporteMantenimientoService service;

    @BeforeEach
    void preparar() throws Exception {
        repo = mock(RegistromantenimientoRepository.class);
        detalleRepo = mock(DetallemantenimientoRepository.class);
        cloudinary = mock(CloudinaryService.class);
        registroService = mock(RegistromantenimientoService.class);
        service = new ReporteMantenimientoService(repo, detalleRepo, cloudinary, registroService);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(registroService.convertirADTO(any())).thenReturn(new RegistromantenimientoDTO());
        when(cloudinary.uploadImage(any(), anyString())).thenReturn(Map.of("url", "https://img/r.jpg", "public_id", "r1"));
    }

    private RegistromantenimientoEntity registro(String tipo, int estado, int paquetes) {
        TipomantenimientoEntity t = new TipomantenimientoEntity();
        t.setNombretipom(tipo);
        EstadomantenimientoEntity e = new EstadomantenimientoEntity();
        e.setIdEstadomantenimiento(estado);
        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        r.setIdRegistromantenimiento(10);
        r.setTipoMantenimiento(t);
        r.setEstadoMantenimiento(e);
        when(repo.findById(10)).thenReturn(Optional.of(r));
        when(detalleRepo.listarPorRegistro(10)).thenReturn(
                java.util.Collections.nCopies(paquetes, new DetallemantenimientoEntity()));
        return r;
    }

    private static MockMultipartFile imagen() {
        return new MockMultipartFile("imagen", "r.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }

    @Test
    void guardaLaImagenEnUnCorrectivoDeUnSoloPaquete() throws Exception {
        RegistromantenimientoEntity r = registro("Correctivo", 2, 1);
        service.subir(10, imagen());
        assertEquals("https://img/r.jpg", r.getReporteImagen());
        assertEquals("r1", r.getReporteImagenPublicId());
    }

    @Test
    void reemplazaLaImagenAnteriorBorrandola() throws Exception {
        RegistromantenimientoEntity r = registro("Correctivo", 2, 1);
        r.setReporteImagenPublicId("vieja");
        service.subir(10, imagen());
        verify(cloudinary).deleteImage("vieja");
        assertEquals("r1", r.getReporteImagenPublicId());
    }

    @Test
    void rechazaUnPreventivo() throws Exception {
        registro("Preventivo", 2, 1);
        assertThrows(IllegalArgumentException.class, () -> service.subir(10, imagen()));
        verify(cloudinary, never()).uploadImage(any(), anyString());
    }

    @Test
    void rechazaUnCorrectivoConVariosPaquetes() throws Exception {
        registro("Correctivo", 2, 2);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.subir(10, imagen()));
        assertTrue(e.getMessage().contains("un solo paquete"));
        verify(cloudinary, never()).uploadImage(any(), anyString());
    }

    @Test
    void rechazaDenegadosArchivosQueNoSonImagenYVacios() throws Exception {
        registro("Correctivo", 4, 1);
        assertThrows(IllegalArgumentException.class, () -> service.subir(10, imagen()));
        registro("Correctivo", 2, 1);
        assertThrows(IllegalArgumentException.class,
                () -> service.subir(10, new MockMultipartFile("imagen", "r.pdf", "application/pdf", new byte[]{1})));
        assertThrows(IllegalArgumentException.class,
                () -> service.subir(10, new MockMultipartFile("imagen", "r.jpg", "image/jpeg", new byte[0])));
        assertThrows(IllegalArgumentException.class, () -> service.subir(10, null));
    }

    @Test
    void quitarLimpiaLaImagenYLaBorraDeCloudinary() throws Exception {
        RegistromantenimientoEntity r = registro("Correctivo", 2, 1);
        r.setReporteImagen("https://img/r.jpg");
        r.setReporteImagenPublicId("r1");
        service.quitar(10);
        verify(cloudinary).deleteImage("r1");
        assertNull(r.getReporteImagen());
        assertNull(r.getReporteImagenPublicId());
    }
}
