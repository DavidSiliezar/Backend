package Api.Cocesna.Accidente;

import Api.Cocesna.Accidente.DTO.AccidenteDTO;
import Api.Cocesna.Accidente.Entity.AccidenteEntity;
import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Accidente.Service.AccidenteService;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Config.CloudinaryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccidenteDescripcionTest {

    private static final String DESCRIPCION_VALIDA = "El vehículo fue golpeado en la parte trasera mientras esperaba en el semáforo de la avenida.";

    private AccidenteRepository repo;
    private AccidenteService service;

    @BeforeEach
    void preparar() {
        repo = mock(AccidenteRepository.class);
        service = new AccidenteService(repo, mock(AsignacionvehiculoRepository.class), mock(CloudinaryService.class));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private AccidenteDTO dto(String descripcion) {
        AccidenteDTO d = new AccidenteDTO();
        d.setFechaaccidente(new Date());
        d.setLugar("Bulevar de los Héroes");
        d.setDescripcion(descripcion);
        return d;
    }

    @Test
    void rechazaDescripcionCortaOVaciaAlCrear() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(dto("Choque leve"), null));
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(dto(null), null));
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(dto("   " + "a".repeat(15) + "   "), null));
        verify(repo, never()).save(any());
    }

    @Test
    void aceptaDescripcionDeAlMenos20Caracteres() throws Exception {
        service.insertarDatos(dto(DESCRIPCION_VALIDA), null);
        verify(repo).save(any());
    }

    @Test
    void alEditarSoloExigeLongitudSiLaDescripcionCambia() throws Exception {
        AccidenteEntity existente = new AccidenteEntity();
        existente.setIdAccidente(5);
        existente.setDescripcion("Choque leve");
        when(repo.findById(5)).thenReturn(Optional.of(existente));

        service.actualizarParcial(5, Map.of("descripcion", "Choque leve"));
        assertThrows(IllegalArgumentException.class, () -> service.actualizarParcial(5, Map.of("descripcion", "Choque fuerte")));
        service.actualizarParcial(5, Map.of("descripcion", DESCRIPCION_VALIDA));
    }

    @Test
    void elLimiteEs20Caracteres() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(dto("a".repeat(19)), null));
        service.insertarDatos(dto("a".repeat(20)), null);
        verify(repo).save(any());
    }
}
