package Api.Cocesna.Rol;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Rol.DTO.RolDTO;
import Api.Cocesna.Rol.Entity.RolEntity;
import Api.Cocesna.Rol.Repository.RolRepository;
import Api.Cocesna.Rol.Service.RolService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RolServiceTest {

    @Mock
    private RolRepository repo;

    private RolService service;

    @BeforeEach
    void setUp() {
        service = new RolService(repo);
    }

    @Test
    @DisplayName("Debe lanzar ResourceNotFoundException si el ID no existe")
    void testBuscarPorIdNoEncontrado() {
        when(repo.findById(99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.buscarPorId(99));
    }

    @Test
    @DisplayName("Debe actualizar parcialmente un rol con PATCH")
    void testActualizarParcial() {
        RolEntity existente = new RolEntity();
        existente.setIdRol(1);
        existente.setNombrerol("Motorista");

        when(repo.findById(1)).thenReturn(Optional.of(existente));
        when(repo.save(any(RolEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> patch = new HashMap<>();
        patch.put("nombrerol", "Conductor Principal");

        RolDTO resultado = service.actualizarParcial(1, patch);

        assertNotNull(resultado);
        assertEquals("Conductor Principal", resultado.getNombrerol());
        verify(repo, times(1)).save(existente);
    }
}
