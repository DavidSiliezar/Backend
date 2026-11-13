package Api.Cocesna.Cotizacion;

import Api.Cocesna.Cotizacion.DTO.CotizacionDTO;
import Api.Cocesna.Cotizacion.DTO.ElegirCotizacionDTO;
import Api.Cocesna.Cotizacion.Entity.CotizacionEntity;
import Api.Cocesna.Cotizacion.Repository.CotizacionRepository;
import Api.Cocesna.Cotizacion.Service.CotizacionService;
import Api.Cocesna.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Taller.Entity.TallerEntity;
import Api.Cocesna.Taller.Repository.TallerRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class CotizacionServiceTest {

    private CotizacionRepository repo;
    private RegistromantenimientoRepository registroRepo;
    private TallerRepository tallerRepo;
    private CotizacionService service;

    private RegistromantenimientoEntity registro;
    private final List<CotizacionEntity> guardadas = new ArrayList<>();
    private int siguienteId = 1;

    @BeforeEach
    void preparar() {
        repo = mock(CotizacionRepository.class);
        registroRepo = mock(RegistromantenimientoRepository.class);
        tallerRepo = mock(TallerRepository.class);
        service = new CotizacionService(repo, registroRepo, tallerRepo, mock(UsuarioRepository.class));

        registro = new RegistromantenimientoEntity();
        registro.setIdRegistromantenimiento(10);
        registro.setEstadoMantenimiento(estado(1));
        when(registroRepo.findById(10)).thenReturn(Optional.of(registro));
        when(registroRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        when(repo.delRegistro(10)).thenAnswer(i -> {
            List<CotizacionEntity> copia = new ArrayList<>(guardadas);
            copia.sort((a, b) -> a.getMonto().compareTo(b.getMonto()));
            return copia;
        });
        when(repo.save(any(CotizacionEntity.class))).thenAnswer(i -> {
            CotizacionEntity c = i.getArgument(0);
            if (c.getIdCotizacion() == null) {
                c.setIdCotizacion(siguienteId++);
                guardadas.add(c);
            }
            return c;
        });
        when(repo.saveAll(any())).thenAnswer(i -> i.getArgument(0));
        when(repo.findById(anyInt())).thenAnswer(i -> guardadas.stream().filter(c -> c.getIdCotizacion().equals(i.getArgument(0))).findFirst());
        when(repo.existsByRegistro_IdRegistromantenimientoAndTaller_IdTaller(anyInt(), anyInt())).thenAnswer(i ->
                guardadas.stream().anyMatch(c -> c.getTaller().getIdTaller().equals(i.getArgument(1))));
        doAnswer(i -> { guardadas.remove(i.getArgument(0)); return null; }).when(repo).delete(any(CotizacionEntity.class));

        for (int t = 1; t <= 3; t++) {
            TallerEntity taller = new TallerEntity();
            taller.setIdTaller(t);
            taller.setNombretaller("Taller " + t);
            when(tallerRepo.findById(t)).thenReturn(Optional.of(taller));
        }
    }

    private static EstadomantenimientoEntity estado(int id) {
        EstadomantenimientoEntity e = new EstadomantenimientoEntity();
        e.setIdEstadomantenimiento(id);
        return e;
    }

    private static CotizacionDTO cot(int taller, String monto) {
        CotizacionDTO d = new CotizacionDTO();
        d.setIdTaller(taller);
        d.setMonto(new BigDecimal(monto));
        return d;
    }

    private static ElegirCotizacionDTO motivo(String m) {
        ElegirCotizacionDTO d = new ElegirCotizacionDTO();
        d.setMotivo(m);
        return d;
    }

    private CotizacionEntity deTaller(int idTaller) {
        return guardadas.stream().filter(c -> c.getTaller().getIdTaller() == idTaller).findFirst().orElseThrow();
    }

    @Test
    void ordenaPorMontoYMarcaLaMasBarata() {
        service.agregar(10, cot(1, "300.00"), null);
        List<CotizacionDTO> lista = service.agregar(10, cot(2, "250.50"), null);

        assertEquals(2, lista.size());
        assertEquals("Taller 2", lista.get(0).getNombreTaller());
        assertTrue(lista.get(0).isMasBarata());
        assertFalse(lista.get(1).isMasBarata());
    }

    @Test
    void conUnaSolaCotizacionNoSeMarcaNiSeEligeNada() {
        List<CotizacionDTO> lista = service.agregar(10, cot(1, "300.00"), null);
        assertFalse(lista.get(0).isMasBarata());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.elegir(guardadas.get(0).getIdCotizacion(), motivo(null)));
        assertTrue(e.getMessage().contains("al menos 2"));
    }

    @Test
    void unTallerNoPuedeCotizarDosVeces() {
        service.agregar(10, cot(1, "300"), null);
        assertThrows(IllegalArgumentException.class, () -> service.agregar(10, cot(1, "280"), null));
    }

    @Test
    void rechazaMontosInvalidosYTalleresInexistentes() {
        assertThrows(IllegalArgumentException.class, () -> service.agregar(10, cot(1, "0"), null));
        assertThrows(IllegalArgumentException.class, () -> service.agregar(10, cot(1, "-5"), null));
        assertThrows(Api.Cocesna.Exception.ResourceNotFoundException.class, () -> service.agregar(10, cot(99, "100"), null));
    }

    @Test
    void elegirLaMasBarataNoPideMotivoYFijaElTaller() {
        service.agregar(10, cot(1, "300"), null);
        service.agregar(10, cot(2, "250"), null);

        List<CotizacionDTO> lista = service.elegir(deTaller(2).getIdCotizacion(), motivo(null));

        assertTrue(lista.stream().filter(c -> c.getIdTaller() == 2).findFirst().orElseThrow().isElegida());
        assertEquals(2, registro.getTaller().getIdTaller());
        assertNull(deTaller(2).getMotivoEleccion());
    }

    @Test
    void elegirUnaMasCaraExigeMotivoYLoGuarda() {
        service.agregar(10, cot(1, "300"), null);
        service.agregar(10, cot(2, "250"), null);
        Integer id = deTaller(1).getIdCotizacion();

        assertThrows(IllegalArgumentException.class, () -> service.elegir(id, motivo(null)));
        assertThrows(IllegalArgumentException.class, () -> service.elegir(id, motivo("corto")));

        service.elegir(id, motivo("  Es el único con repuesto original disponible  "));
        assertEquals("Es el único con repuesto original disponible", deTaller(1).getMotivoEleccion());
        assertEquals(1, registro.getTaller().getIdTaller());
    }

    @Test
    void conUnEmpateCualquieraDeLasMasBaratasSeEligeSinMotivo() {
        service.agregar(10, cot(1, "200"), null);
        service.agregar(10, cot(2, "200"), null);
        service.agregar(10, cot(3, "350"), null);
        assertDoesNotThrow(() -> service.elegir(deTaller(2).getIdCotizacion(), motivo(null)));
    }

    @Test
    void conEleccionHechaNoSeAgreganNiSeQuitanCotizacionesHastaDeshacerla() {
        service.agregar(10, cot(1, "300"), null);
        service.agregar(10, cot(2, "250"), null);
        service.elegir(deTaller(2).getIdCotizacion(), motivo(null));

        assertThrows(IllegalArgumentException.class, () -> service.agregar(10, cot(3, "100"), null));
        assertThrows(IllegalArgumentException.class, () -> service.eliminar(deTaller(2).getIdCotizacion()));

        service.deshacerEleccion(10);
        assertTrue(guardadas.stream().noneMatch(c -> c.getElegida() == 1));
        assertEquals(3, service.agregar(10, cot(3, "100"), null).size());
    }

    @Test
    void noSeCotizaUnMantenimientoCompletadoNiDenegado() {
        registro.setEstadoMantenimiento(estado(3));
        assertThrows(IllegalArgumentException.class, () -> service.agregar(10, cot(1, "100"), null));
        registro.setEstadoMantenimiento(estado(4));
        assertThrows(IllegalArgumentException.class, () -> service.agregar(10, cot(1, "100"), null));
    }
}
