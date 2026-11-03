package ApiFleetManager.FleetManager.Detallemantenimiento.Service;

import ApiFleetManager.FleetManager.Detallemantenimiento.DTO.DetallemantenimientoDTO;
import ApiFleetManager.FleetManager.Detallemantenimiento.Entity.DetallemantenimientoEntity;
import ApiFleetManager.FleetManager.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Registromantenimiento.Repository.RegistromantenimientoRepository;
import ApiFleetManager.FleetManager.Servicios.Repository.ServicioRepository;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional(readOnly = true)
public class DetallemantenimientoService {

    private final DetallemantenimientoRepository repo;
    private final RegistromantenimientoRepository registroRepo;
    private final ServicioRepository servicioRepo;

    public DetallemantenimientoService(DetallemantenimientoRepository repo,
                                       RegistromantenimientoRepository registroRepo,
                                       ServicioRepository servicioRepo) {
        this.repo = repo;
        this.registroRepo = registroRepo;
        this.servicioRepo = servicioRepo;
    }

    @Transactional
    public DetallemantenimientoDTO insertarDatos(@Valid DetallemantenimientoDTO jsonData) {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        DetallemantenimientoEntity entity = convertirAEntity(jsonData);
        DetallemantenimientoEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public DetallemantenimientoDTO convertirADTO(DetallemantenimientoEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        DetallemantenimientoDTO objDTO = new DetallemantenimientoDTO();
        objDTO.setIdDetallemantenimiento(entitySave.getIdDetallemantenimiento());
        objDTO.setCantidad(entitySave.getCantidad());
        objDTO.setCosto(entitySave.getCosto());
        if (entitySave.getRegistroMantenimiento() != null) {
            objDTO.setFkRegistromantenimiento(entitySave.getRegistroMantenimiento().getIdRegistromantenimiento());
        }
        if (entitySave.getServicio() != null) {
            objDTO.setFkServicios(entitySave.getServicio().getIdServicio());
            objDTO.setNombreServicio(entitySave.getServicio().getNombremantenimiento());
        }
        return objDTO;
    }

    public DetallemantenimientoEntity convertirAEntity(@Valid DetallemantenimientoDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        DetallemantenimientoEntity objEntity = new DetallemantenimientoEntity();
        objEntity.setCantidad(jsonData.getCantidad());
        objEntity.setCosto(jsonData.getCosto());
        if (jsonData.getFkRegistromantenimiento() != null) {
            objEntity.setRegistroMantenimiento(registroRepo.getReferenceById(jsonData.getFkRegistromantenimiento()));
        }
        if (jsonData.getFkServicios() != null) {
            objEntity.setServicio(servicioRepo.getReferenceById(jsonData.getFkServicios()));
        }
        return objEntity;
    }

    public List<DetallemantenimientoDTO> listarTodos() {
        List<DetallemantenimientoEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public DetallemantenimientoDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Detalle de mantenimiento no encontrado con ID: " + id));
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("Detalle de mantenimiento no encontrado para eliminar con ID: " + id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public DetallemantenimientoDTO actualizarInfo(Integer id, @Valid DetallemantenimientoDTO dto) {
        DetallemantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Detalle de mantenimiento no encontrado para actualizar con ID: " + id));

        entidad.setCantidad(dto.getCantidad());
        entidad.setCosto(dto.getCosto());
        if (dto.getFkRegistromantenimiento() != null) {
            entidad.setRegistroMantenimiento(registroRepo.getReferenceById(dto.getFkRegistromantenimiento()));
        }
        if (dto.getFkServicios() != null) {
            entidad.setServicio(servicioRepo.getReferenceById(dto.getFkServicios()));
        }
        DetallemantenimientoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public DetallemantenimientoDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        DetallemantenimientoEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Detalle de mantenimiento no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("cantidad") && campos.get("cantidad") != null) {
            entidad.setCantidad(Integer.valueOf(campos.get("cantidad").toString()));
        }
        if (campos.containsKey("costo") && campos.get("costo") != null) {
            entidad.setCosto(Double.valueOf(campos.get("costo").toString()));
        }
        if (campos.containsKey("fkRegistromantenimiento") && campos.get("fkRegistromantenimiento") != null) {
            Integer fkReg = Integer.valueOf(campos.get("fkRegistromantenimiento").toString());
            entidad.setRegistroMantenimiento(registroRepo.getReferenceById(fkReg));
        }
        if (campos.containsKey("fkServicios") && campos.get("fkServicios") != null) {
            Integer fkServ = Integer.valueOf(campos.get("fkServicios").toString());
            entidad.setServicio(servicioRepo.getReferenceById(fkServ));
        }

        DetallemantenimientoEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }
}

