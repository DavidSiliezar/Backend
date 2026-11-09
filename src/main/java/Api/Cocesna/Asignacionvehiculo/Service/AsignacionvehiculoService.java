package Api.Cocesna.Asignacionvehiculo.Service;

import Api.Cocesna.Asignacionvehiculo.DTO.AsignacionvehiculoDTO;
import Api.Cocesna.Asignacionvehiculo.Entity.AsignacionvehiculoEntity;
import Api.Cocesna.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional(readOnly = true)
public class AsignacionvehiculoService {

    private final AsignacionvehiculoRepository repo;
    private final UsuarioRepository usuarioRepo;
    private final VehiculoRepository vehiculoRepo;

    public AsignacionvehiculoService(AsignacionvehiculoRepository repo,
                                     UsuarioRepository usuarioRepo,
                                     VehiculoRepository vehiculoRepo) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
        this.vehiculoRepo = vehiculoRepo;
    }

    @Transactional
    public AsignacionvehiculoDTO insertarDatos(@Valid AsignacionvehiculoDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        validarReglas(jsonData);
        AsignacionvehiculoEntity entity = convertirAEntity(jsonData);
        AsignacionvehiculoEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public static final String CONDUCTOR_ACTUAL = "CONDUCTOR_ACTUAL";
    public static final String PERSONAL_ASIGNADO = "PERSONAL_ASIGNADO";

    private void validarReglas(AsignacionvehiculoDTO dto) {
        if (dto.getFkUsuario() == null || dto.getFkVehiculo() == null) return;
        String obs = dto.getObservaciones();
        List<AsignacionvehiculoEntity> delUsuario = repo.findByUsuarioId(dto.getFkUsuario());
        if (PERSONAL_ASIGNADO.equals(obs)) {
            Api.Cocesna.Usuario.Entity.UsuarioEntity usuario = usuarioRepo.findById(dto.getFkUsuario())
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con id " + dto.getFkUsuario()));
            if (usuario.getRol() != null && "Conductor".equalsIgnoreCase(usuario.getRol().getNombrerol())) {
                throw new IllegalArgumentException("Los conductores se asignan como conductor del vehículo, no como personal.");
            }
            boolean repetido = delUsuario.stream().anyMatch(a -> PERSONAL_ASIGNADO.equals(a.getObservaciones())
                    && a.getVehiculo() != null && dto.getFkVehiculo().equals(a.getVehiculo().getIdVehiculo()));
            if (repetido) throw new IllegalArgumentException("Esa persona ya está asignada a este vehículo.");
        } else if (CONDUCTOR_ACTUAL.equals(obs)) {
            boolean enOtro = delUsuario.stream().anyMatch(a -> CONDUCTOR_ACTUAL.equals(a.getObservaciones())
                    && a.getVehiculo() != null && !dto.getFkVehiculo().equals(a.getVehiculo().getIdVehiculo()));
            if (enOtro) throw new IllegalArgumentException("El conductor ya está asignado a otro vehículo.");
        }
    }

    public AsignacionvehiculoDTO convertirADTO(AsignacionvehiculoEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        AsignacionvehiculoDTO objDTO = new AsignacionvehiculoDTO();
        objDTO.setIdAsignacion(entitySave.getIdAsignacion());
        objDTO.setFechaasignacion(entitySave.getFechaasignacion());
        objDTO.setObservaciones(entitySave.getObservaciones());
        objDTO.setPresupuestoMensual(entitySave.getPresupuestoMensual());

        if (entitySave.getUsuario() != null) {
            objDTO.setFkUsuario(entitySave.getUsuario().getIdUsuario());
            objDTO.setNombreUsuario(entitySave.getUsuario().getNombre() + " " + entitySave.getUsuario().getApellido());
        }
        if (entitySave.getVehiculo() != null) {
            objDTO.setFkVehiculo(entitySave.getVehiculo().getIdVehiculo());
            objDTO.setPlacaVehiculo(entitySave.getVehiculo().getPlaca());
        }
        return objDTO;
    }

    public AsignacionvehiculoEntity convertirAEntity(@Valid AsignacionvehiculoDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        AsignacionvehiculoEntity objEntity = new AsignacionvehiculoEntity();
        objEntity.setFechaasignacion(jsonData.getFechaasignacion());
        objEntity.setObservaciones(jsonData.getObservaciones());
        objEntity.setPresupuestoMensual(jsonData.getPresupuestoMensual());

        if (jsonData.getFkUsuario() != null) {
            objEntity.setUsuario(usuarioRepo.getReferenceById(jsonData.getFkUsuario()));
        }
        if (jsonData.getFkVehiculo() != null) {
            Api.Cocesna.Vehiculo.Entity.VehiculoEntity vehiculo = vehiculoRepo.findById(jsonData.getFkVehiculo())
                .orElseThrow(() -> new ResourceNotFoundException("Vehiculo no encontrado con id " + jsonData.getFkVehiculo()));
            objEntity.setVehiculo(vehiculo);
            
        }
        return objEntity;
    }

    public List<AsignacionvehiculoDTO> buscarPorUsuario(Integer idUsuario) {
        if (idUsuario == null) return java.util.Collections.emptyList();
        List<AsignacionvehiculoEntity> lista = repo.findByUsuarioId(idUsuario);
        if (lista == null || lista.isEmpty()) return java.util.Collections.emptyList();
        return lista.stream().map(this::convertirADTO).collect(Collectors.toList());
    }

    public org.springframework.data.domain.Page<AsignacionvehiculoDTO> listarTodos(int page, int size, String sort) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by(sort));
        org.springframework.data.domain.Page<AsignacionvehiculoEntity> entidades = repo.findAll(pageable);
        return entidades.map(this::convertirADTO);
    }

    public AsignacionvehiculoDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Asignación no encontrada con ID: " + id));
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Asignación no encontrada para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public AsignacionvehiculoDTO actualizarInfo(Integer id, @Valid AsignacionvehiculoDTO dto) {
        AsignacionvehiculoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Asignación no encontrada para actualizar con ID: " + id));

        entidad.setFechaasignacion(dto.getFechaasignacion());
        entidad.setObservaciones(dto.getObservaciones());

        if (dto.getFkUsuario() != null) {
            entidad.setUsuario(usuarioRepo.getReferenceById(dto.getFkUsuario()));
        }
        if (dto.getFkVehiculo() != null) {
            entidad.setVehiculo(vehiculoRepo.getReferenceById(dto.getFkVehiculo()));
        }
        AsignacionvehiculoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public AsignacionvehiculoDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        AsignacionvehiculoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Asignación no encontrada para actualizar con ID: " + id));

        if (campos.containsKey("observaciones") && campos.get("observaciones") != null) {
            entidad.setObservaciones((String) campos.get("observaciones"));
        }
        if (campos.containsKey("fkUsuario") && campos.get("fkUsuario") != null) {
            Integer fkUsuario = Integer.valueOf(campos.get("fkUsuario").toString());
            entidad.setUsuario(usuarioRepo.getReferenceById(fkUsuario));
        }
        if (campos.containsKey("fkVehiculo") && campos.get("fkVehiculo") != null) {
            Integer fkVehiculo = Integer.valueOf(campos.get("fkVehiculo").toString());
            entidad.setVehiculo(vehiculoRepo.getReferenceById(fkVehiculo));
        }

        AsignacionvehiculoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

