package Api.Cocesna.Registromantenimiento;

import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Estadomantenimiento.Entity.EstadomantenimientoEntity;
import Api.Cocesna.Estadomantenimiento.Repository.EstadomantenimientoRepository;
import Api.Cocesna.Prioridadmantenimiento.Repository.PrioridadmantenimientoRepository;
import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Entity.RegistromantenimientoEntity;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Registromantenimiento.Service.RegistromantenimientoService;
import Api.Cocesna.Taller.Repository.TallerRepository;
import Api.Cocesna.Tipomantenimiento.Repository.TipomantenimientoRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistromantenimientoRechazadoTest {

    private RegistromantenimientoRepository repo;
    private RegistromantenimientoService service;

    private static EstadomantenimientoEntity estado(int id) {
        EstadomantenimientoEntity e = new EstadomantenimientoEntity();
        e.setIdEstadomantenimiento(id);
        return e;
    }

    @BeforeEach
    void preparar() {
        repo = mock(RegistromantenimientoRepository.class);
        EstadomantenimientoRepository estados = mock(EstadomantenimientoRepository.class);
        when(estados.getReferenceById(anyInt())).thenAnswer(i -> estado(i.getArgument(0)));
        service = new RegistromantenimientoService(repo, mock(VehiculoRepository.class), mock(TallerRepository.class),
                mock(TipomantenimientoRepository.class), mock(AccidenteRepository.class), estados,
                mock(PrioridadmantenimientoRepository.class), mock(CloudinaryService.class), mock(UsuarioRepository.class));
        when(repo.save(any(RegistromantenimientoEntity.class))).thenAnswer(i -> i.getArgument(0));
    }

    private RegistromantenimientoEntity registro(int idEstado) {
        RegistromantenimientoEntity r = new RegistromantenimientoEntity();
        r.setIdRegistromantenimiento(10);
        r.setFechaentrada(new Date());
        r.setEstadoMantenimiento(estado(idEstado));
        when(repo.findById(10)).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    @DisplayName("Un mantenimiento rechazado no se puede completar")
    void rechazadoNoSeCompleta() {
        registro(4);
        assertThrows(IllegalArgumentException.class, () -> service.actualizarParcial(10, Map.of("fkEstadoMantenimiento", 3)));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Un mantenimiento rechazado no se puede rechazar de nuevo")
    void rechazadoNoSeRechazaDeNuevo() {
        registro(4);
        assertThrows(IllegalArgumentException.class, () -> service.actualizarParcial(10, Map.of("fkEstadoMantenimiento", 4, "observaciones", "otra razon")));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Un mantenimiento en proceso sí se puede rechazar o completar")
    void enProcesoSigueFuncionando() {
        RegistromantenimientoEntity r = registro(2);
        service.actualizarParcial(10, Map.of("fkEstadoMantenimiento", 4));
        assertEquals(4, r.getEstadoMantenimiento().getIdEstadomantenimiento());

        RegistromantenimientoEntity otro = registro(2);
        service.actualizarParcial(10, Map.of("fkEstadoMantenimiento", 3));
        assertEquals(3, otro.getEstadoMantenimiento().getIdEstadomantenimiento());
    }

    @Test
    @DisplayName("Al editar un rechazado se puede guardar manteniendo el rechazo, pero no pasarlo a completado")
    void edicionDeRechazado() throws Exception {
        registro(4);
        RegistromantenimientoDTO igual = new RegistromantenimientoDTO();
        igual.setFechaentrada(new Date());
        igual.setFkEstadoMantenimiento(4);
        service.actualizarInfo(10, igual, null);

        RegistromantenimientoDTO aprobado = new RegistromantenimientoDTO();
        aprobado.setFechaentrada(new Date());
        aprobado.setFkEstadoMantenimiento(3);
        assertThrows(IllegalArgumentException.class, () -> service.actualizarInfo(10, aprobado, null));
    }
}
