package Api.Cocesna.Uso;

import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.Uso.DTO.*;
import Api.Cocesna.Uso.Entity.UsoConductorEntity;
import Api.Cocesna.Uso.Entity.UsoVehiculoEntity;
import Api.Cocesna.Uso.Repository.UsoVehiculoRepository;
import Api.Cocesna.Uso.Service.UsoVehiculoService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UsoVehiculoServiceTest {

    private UsoVehiculoRepository repo;
    private VehiculoRepository vehiculoRepo;
    private SitioRepository sitioRepo;
    private UsuarioRepository usuarioRepo;
    private CloudinaryService cloudinary;
    private UsoVehiculoService service;

    private VehiculoEntity vehiculo;
    private SitioEntity sitio;
    private UsuarioEntity david;

    private static final String FIRMA = "data:image/png;base64,aGVsbG8=";

    @BeforeEach
    void preparar() throws Exception {
        repo = mock(UsoVehiculoRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        sitioRepo = mock(SitioRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        cloudinary = mock(CloudinaryService.class);
        service = new UsoVehiculoService(repo, vehiculoRepo, sitioRepo, usuarioRepo, cloudinary);

        vehiculo = new VehiculoEntity();
        vehiculo.setIdVehiculo(1);
        vehiculo.setPlaca("MI-1079");
        vehiculo.setKilometraje(1000.0);
        vehiculo.setEstado("Operativo");

        sitio = new SitioEntity();
        sitio.setIdSitio(5);
        sitio.setNombre("Aeropuerto");
        sitio.setActivo(1);

        david = usuario(10, "David");

        when(usuarioRepo.findByCorreo("david@x.com")).thenReturn(Optional.of(david));
        when(vehiculoRepo.findById(1)).thenReturn(Optional.of(vehiculo));
        when(sitioRepo.findById(5)).thenReturn(Optional.of(sitio));
        when(cloudinary.uploadBytes(any(), anyString())).thenReturn("https://img/firma.png");
        when(repo.saveAndFlush(any(UsoVehiculoEntity.class))).thenAnswer(i -> {
            UsoVehiculoEntity u = i.getArgument(0);
            u.setIdUso(99);
            return u;
        });
        when(repo.save(any(UsoVehiculoEntity.class))).thenAnswer(i -> i.getArgument(0));
    }

    private UsuarioEntity usuario(int id, String nombre) {
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setNombre(nombre);
        u.setApellido("Prueba");
        return u;
    }

    private UsoConductorDTO conductor(int id, String iniciales, String firma) {
        UsoConductorDTO c = new UsoConductorDTO();
        c.setIdUsuario(id);
        c.setIniciales(iniciales);
        c.setFirmaBase64(firma);
        return c;
    }

    private UsoSalidaDTO salida(int km, UsoConductorDTO... conductores) {
        UsoSalidaDTO dto = new UsoSalidaDTO();
        dto.setIdVehiculo(1);
        dto.setIdSitio(5);
        dto.setKmSalida(km);
        dto.setNivelCombustible("3/4");
        dto.setConductores(List.of(conductores));
        return dto;
    }

    @Test
    void salidaCorrectaMarcaVehiculoEnUsoYGuardaConductores() {
        UsoDTO uso = service.registrarSalida(salida(1050, conductor(10, "Delta Sierra", FIRMA)), "david@x.com");

        assertEquals("EN_USO", uso.getEstado());
        assertEquals("MI-1079", uso.getPlaca());
        assertEquals(1, uso.getConductores().size());
        assertTrue(uso.getConductores().get(0).getEsPrincipal());
        assertEquals("https://img/firma.png", uso.getConductores().get(0).getFirmaSalidaUrl());
        assertEquals("En uso", vehiculo.getEstado());
    }

    @Test
    void salidaPermiteVariosConductores() {
        UsuarioEntity eli = usuario(11, "Eli");
        when(usuarioRepo.findById(11)).thenReturn(Optional.of(eli));
        UsoDTO uso = service.registrarSalida(
                salida(1050, conductor(11, "Echo Lima", null), conductor(10, "Delta Sierra", FIRMA)), "david@x.com");

        assertEquals(2, uso.getConductores().size());
        assertEquals(10, uso.getConductores().get(0).getIdUsuario(), "El que registra va primero y es el principal");
    }

    @Test
    void noPermiteSalirConVehiculoYaEnUso() {
        when(repo.existsByVehiculo_IdVehiculoAndEstado(1, "EN_USO")).thenReturn(true);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salida(1050, conductor(10, "DS", FIRMA)), "david@x.com"));
        assertTrue(e.getMessage().contains("ya está en uso"));
    }

    @Test
    void noPermiteVehiculoEnMantenimiento() {
        vehiculo.setEstado("Mantenimiento");
        assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salida(1050, conductor(10, "DS", FIRMA)), "david@x.com"));
    }

    @Test
    void noPermiteKilometrajeMenorAlUltimoRegistrado() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salida(900, conductor(10, "DS", FIRMA)), "david@x.com"));
        assertTrue(e.getMessage().contains("1000"));
    }

    @Test
    void exigeFirmaYInicialesDelPrincipal() {
        assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salida(1050, conductor(10, "DS", null)), "david@x.com"));
        assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salida(1050, conductor(10, " ", FIRMA)), "david@x.com"));
    }

    @Test
    void elQueRegistraDebeIncluirseComoConductor() {
        UsuarioEntity eli = usuario(11, "Eli");
        when(usuarioRepo.findById(11)).thenReturn(Optional.of(eli));
        assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salida(1050, conductor(11, "EL", FIRMA)), "david@x.com"));
    }

    @Test
    void nivelDeCombustibleInvalidoSeRechaza() {
        UsoSalidaDTO dto = salida(1050, conductor(10, "DS", FIRMA));
        dto.setNivelCombustible("9/9");
        assertThrows(IllegalArgumentException.class, () -> service.registrarSalida(dto, "david@x.com"));
    }

    private UsoVehiculoEntity usoAbierto() {
        UsoVehiculoEntity uso = new UsoVehiculoEntity();
        uso.setIdUso(99);
        uso.setVehiculo(vehiculo);
        uso.setSitio(sitio);
        uso.setKmSalida(1050);
        uso.setNivelCombustibleSalida("3/4");
        uso.setUsuarioRegistro(david);
        UsoConductorEntity c = new UsoConductorEntity();
        c.setUso(uso);
        c.setUsuario(david);
        c.setIniciales("DS");
        c.setEsPrincipal(1);
        uso.getConductores().add(c);
        vehiculo.setEstado("En uso");
        when(repo.findById(99)).thenReturn(Optional.of(uso));
        return uso;
    }

    private UsoCierreDTO cierre(int km, String firma) {
        UsoCierreDTO dto = new UsoCierreDTO();
        dto.setKmLlegada(km);
        dto.setNivelCombustible("1/2");
        dto.setFirmas(firma == null ? List.of() : List.of(conductor(10, null, firma)));
        return dto;
    }

    @Test
    void cierreActualizaKilometrajeYLiberaElVehiculo() {
        usoAbierto();
        UsoDTO cerrado = service.cerrar(99, cierre(1120, FIRMA), "david@x.com", false);

        assertEquals("CERRADO", cerrado.getEstado());
        assertEquals(70, cerrado.getKmRecorridos());
        assertEquals(1120.0, vehiculo.getKilometraje());
        assertEquals("Operativo", vehiculo.getEstado());
        assertNotNull(cerrado.getFechaLlegada());
    }

    @Test
    void cierreNoPermiteKilometrajeMenorAlDeSalida() {
        usoAbierto();
        assertThrows(IllegalArgumentException.class, () -> service.cerrar(99, cierre(1000, FIRMA), "david@x.com", false));
    }

    @Test
    void cierreExigeFirmaDelConductorQueCierra() {
        usoAbierto();
        assertThrows(IllegalArgumentException.class, () -> service.cerrar(99, cierre(1120, null), "david@x.com", false));
    }

    @Test
    void unTecnicoAjenoNoPuedeCerrarPeroUnAdminSi() {
        usoAbierto();
        UsuarioEntity otro = usuario(12, "Otro");
        when(usuarioRepo.findByCorreo("otro@x.com")).thenReturn(Optional.of(otro));

        assertThrows(IllegalArgumentException.class, () -> service.cerrar(99, cierre(1120, null), "otro@x.com", false));

        UsoDTO cerrado = service.cerrar(99, cierre(1120, null), "otro@x.com", true);
        assertEquals("CERRADO", cerrado.getEstado());
        assertEquals("Otro Prueba", cerrado.getUsuarioCierre());
    }

    @Test
    void noSePuedeCerrarDosVeces() {
        UsoVehiculoEntity uso = usoAbierto();
        uso.setEstado("CERRADO");
        assertThrows(IllegalArgumentException.class, () -> service.cerrar(99, cierre(1120, FIRMA), "david@x.com", false));
    }

    // ---------------------------------------------------------- otro destino (fuera de los sitios)

    private SitioEntity sitioNombrado(int id, String nombre, String hoja) {
        SitioEntity x = new SitioEntity();
        x.setIdSitio(id);
        x.setNombre(nombre);
        x.setHojaReporte(hoja);
        x.setActivo(1);
        return x;
    }

    private UsoSalidaDTO salidaOtroDestino(String texto) {
        UsoSalidaDTO dto = salida(1050, conductor(10, "Delta Sierra", FIRMA));
        dto.setIdSitio(null);
        dto.setOtroDestino(true);
        dto.setDestinoMision(texto);
        return dto;
    }

    @Test
    void otroDestinoDeUnAdministrativoVaALaOficina() {
        david.setTipoPersonal("ADMINISTRATIVO");
        SitioEntity oficina = sitioNombrado(7, "Oficina", "OF_UNIDAD");
        when(sitioRepo.findFirstByHojaReporteIgnoreCaseOrderByIdSitioAsc("OF_UNIDAD")).thenReturn(Optional.of(oficina));
        UsoDTO uso = service.registrarSalida(salidaOtroDestino("Frontera"), "david@x.com");
        assertEquals("Oficina", uso.getSitio());
        assertEquals("Frontera", uso.getDestinoMision());
    }

    @Test
    void otroDestinoDeUnTecnicoVaAlAreaTecnica() {
        david.setTipoPersonal("TECNICO");
        SitioEntity area = sitioNombrado(8, "Área Técnica", "AREA TECNICA");
        when(sitioRepo.findFirstByHojaReporteIgnoreCaseOrderByIdSitioAsc("AREA TECNICA")).thenReturn(Optional.of(area));
        UsoDTO uso = service.registrarSalida(salidaOtroDestino("Frontera"), "david@x.com");
        assertEquals("Área Técnica", uso.getSitio());
        assertEquals("Frontera", uso.getDestinoMision());
    }

    @Test
    void otroDestinoBuscaPorNombreSiLaHojaNoCoincide() {
        david.setTipoPersonal("ADMINISTRATIVO");
        when(sitioRepo.findFirstByHojaReporteIgnoreCaseOrderByIdSitioAsc(any())).thenReturn(Optional.empty());
        when(sitioRepo.findFirstByNombreIgnoreCaseOrderByIdSitioAsc("Oficina")).thenReturn(Optional.of(sitioNombrado(7, "Oficina", null)));
        assertEquals("Oficina", service.registrarSalida(salidaOtroDestino("Embajada"), "david@x.com").getSitio());
    }

    @Test
    void otroDestinoSinTipoDePersonalPideAsignarlo() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.registrarSalida(salidaOtroDestino("Frontera"), "david@x.com"));
        assertTrue(e.getMessage().contains("tipo de personal"));
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void otroDestinoSinElSitioDaErrorClaro() {
        david.setTipoPersonal("TECNICO");
        when(sitioRepo.findFirstByHojaReporteIgnoreCaseOrderByIdSitioAsc(any())).thenReturn(Optional.empty());
        when(sitioRepo.findFirstByNombreIgnoreCaseOrderByIdSitioAsc(any())).thenReturn(Optional.empty());
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.registrarSalida(salidaOtroDestino("Frontera"), "david@x.com"));
        assertTrue(e.getMessage().contains("Área Técnica"));
    }

    @Test
    void otroDestinoExigeElTexto() {
        david.setTipoPersonal("TECNICO");
        assertThrows(IllegalArgumentException.class, () -> service.registrarSalida(salidaOtroDestino("  "), "david@x.com"));
    }

    @Test
    void sinSitioNiOtroDestinoPideElegirDestino() {
        UsoSalidaDTO dto = salida(1050, conductor(10, "DS", FIRMA));
        dto.setIdSitio(null);
        assertThrows(IllegalArgumentException.class, () -> service.registrarSalida(dto, "david@x.com"));
    }
}
