package Api.Cocesna.Area;

import Api.Cocesna.Area.DTO.AreaDTO;
import Api.Cocesna.Area.Entity.AreaEntity;
import Api.Cocesna.Area.Repository.AreaRepository;
import Api.Cocesna.Area.Service.AreaService;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AreaServiceTest {

    private AreaRepository repo;
    private VehiculoRepository vehiculoRepo;
    private AreaService service;

    @BeforeEach
    void setUp() {
        repo = mock(AreaRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        service = new AreaService(repo, vehiculoRepo);
        when(repo.save(any(AreaEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private AreaDTO dto(String nombre) {
        AreaDTO d = new AreaDTO();
        d.setNombre(nombre);
        d.setSiglas(" gees ");
        d.setEncargado("  Ing.   Encargado  ");
        return d;
    }

    @Test
    @DisplayName("Crear un área limpia los textos y pone las siglas en mayúscula")
    void crea() {
        AreaDTO a = service.crear(dto("  Electromecánica "));
        assertEquals("Electromecánica", a.getNombre());
        assertEquals("GEES", a.getSiglas());
        assertEquals("Ing. Encargado", a.getEncargado());
        assertTrue(a.getActivo());
    }

    @Test
    @DisplayName("No permite dos áreas con el mismo nombre")
    void nombreRepetido() {
        when(repo.existsByNombreIgnoreCase("Electromecánica")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.crear(dto("Electromecánica")));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("No se elimina un área con vehículos: se desactiva")
    void noEliminaConVehiculos() {
        AreaEntity a = new AreaEntity();
        a.setIdArea(4);
        when(repo.findById(4)).thenReturn(Optional.of(a));
        when(vehiculoRepo.countByArea_IdArea(4)).thenReturn(3L);
        assertThrows(IllegalArgumentException.class, () -> service.eliminar(4));
        verify(repo, never()).delete(any());
    }

    @Test
    @DisplayName("Un área sin vehículos sí se puede eliminar")
    void eliminaVacia() {
        AreaEntity a = new AreaEntity();
        a.setIdArea(5);
        when(repo.findById(5)).thenReturn(Optional.of(a));
        when(vehiculoRepo.countByArea_IdArea(5)).thenReturn(0L);
        assertDoesNotThrow(() -> service.eliminar(5));
        verify(repo).delete(a);
    }
}
