package ApiFleetManager.FleetManager.Combustible.Service;

import ApiFleetManager.FleetManager.Config.CloudinaryService;
import org.springframework.web.multipart.MultipartFile;
import ApiFleetManager.FleetManager.Asignacionvehiculo.Repository.AsignacionvehiculoRepository;
import ApiFleetManager.FleetManager.Combustible.DTO.CombustibleDTO;
import ApiFleetManager.FleetManager.Combustible.Entity.CombustibleEntity;
import ApiFleetManager.FleetManager.Combustible.Repository.CombustibleRepository;
import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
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
public class CombustibleService {

    private final CombustibleRepository repo;
    private final ApiFleetManager.FleetManager.Vehiculo.Repository.VehiculoRepository vehiculoRepo;
    private final ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository usuarioRepo;
    private final CloudinaryService cloudinaryService;
    private final ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService notificacionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ApiFleetManager.FleetManager.Gasolinera.Repository.GasolineraRepository gasolineraRepo;

    public CombustibleService(CombustibleRepository repo,
                              ApiFleetManager.FleetManager.Vehiculo.Repository.VehiculoRepository vehiculoRepo,
                              ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository usuarioRepo,
                              CloudinaryService cloudinaryService,
                              ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService notificacionService) {
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.usuarioRepo = usuarioRepo;
        this.cloudinaryService = cloudinaryService;
        this.notificacionService = notificacionService;
    }

    private void validarTipoCombustibleVehiculo(ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity vehiculo, String tipoCarga) {
        if (vehiculo == null || tipoCarga == null || tipoCarga.isBlank()) {
            return;
        }
        String tipoVehiculo = vehiculo.getTipocombustible();
        if (tipoVehiculo == null || tipoVehiculo.isBlank()) {
            return;
        }
        boolean valido = "Diésel".equals(tipoVehiculo)
                ? "Diésel".equals(tipoCarga)
                : ("Gasolina Regular".equals(tipoCarga) || "Gasolina Súper".equals(tipoCarga));
        if (!valido) {
            throw new IllegalArgumentException("El vehículo " + vehiculo.getPlaca() + " utiliza " + tipoVehiculo + " y no admite cargas de " + tipoCarga);
        }
    }

    @Transactional
    public CombustibleDTO insertarDatos(@Valid CombustibleDTO jsonData, MultipartFile foto) throws java.io.IOException {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        CombustibleEntity entity = convertirAEntity(jsonData);
        validarTipoCombustibleVehiculo(entity.getVehiculo(), entity.getTipocombustible());
        if (entity.getFechacarga() == null) {
            entity.setFechacarga(new Date());
        }
        if (foto != null && !foto.isEmpty()) {
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "combustibles");
            entity.setImagenfactura(uploadResult.get("url"));
            entity.setImagenfacturaPublicId(uploadResult.get("public_id"));
        }
        CombustibleEntity entitySave = repo.save(entity);
        if (entity.getVehiculo() != null && jsonData.getKilometrajeVehiculo() != null && jsonData.getKilometrajeVehiculo() > 0) {
            try {
                ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity v = entity.getVehiculo();
                if (v.getKilometraje() == null || jsonData.getKilometrajeVehiculo() >= v.getKilometraje()) {
                    v.setKilometraje(jsonData.getKilometrajeVehiculo());
                    vehiculoRepo.save(v);
                }
            } catch (Exception ignored) {}
        }
        return convertirADTO(entitySave);
    }

    public CombustibleDTO convertirADTO(CombustibleEntity entitySave) {
        if (entitySave == null) throw new ApiFleetManager.FleetManager.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        CombustibleDTO objDTO = new CombustibleDTO();
        objDTO.setIdCombustible(entitySave.getIdCombustible());
        objDTO.setGalonestotales(entitySave.getGalonestotales());
        objDTO.setFechacarga(entitySave.getFechacarga());
        objDTO.setCosto(entitySave.getCosto());
        objDTO.setImagenfactura(entitySave.getImagenfactura());
        objDTO.setTipocombustible(entitySave.getTipocombustible());
        objDTO.setEstado(entitySave.getEstado());
        objDTO.setMotivoRechazo(entitySave.getMotivoRechazo());
        objDTO.setEstacion(entitySave.getEstacion());
        try {
            if (entitySave.getGasolinera() != null) {
                objDTO.setFkGasolinera(entitySave.getGasolinera().getIdGasolinera());
                if (objDTO.getEstacion() == null || objDTO.getEstacion().isBlank()) {
                    objDTO.setEstacion(entitySave.getGasolinera().getNombre());
                }
            }
        } catch (Exception e) {
            log.warn("No se pudo cargar la gasolinera del combustible ID {}: {}", entitySave.getIdCombustible(), e.getMessage());
        }
        try {
            if (entitySave.getVehiculo() != null) {
                objDTO.setFkVehiculo(entitySave.getVehiculo().getIdVehiculo());
                objDTO.setPlacaVehiculo(entitySave.getVehiculo().getPlaca());
                objDTO.setKilometrajeVehiculo(entitySave.getVehiculo().getKilometraje());
                if (entitySave.getVehiculo().getTipo() != null && entitySave.getVehiculo().getTipo().getModelo() != null) {
                    objDTO.setModeloVehiculo(entitySave.getVehiculo().getTipo().getModelo().getNombremodelo());
                    if (entitySave.getVehiculo().getTipo().getModelo().getMarca() != null) {
                        objDTO.setMarcaVehiculo(entitySave.getVehiculo().getTipo().getModelo().getMarca().getNombremarca());
                    }
                }
            }
            if (entitySave.getUsuario() != null) {
                objDTO.setFkUsuario(entitySave.getUsuario().getIdUsuario());
                objDTO.setNombreConductor(entitySave.getUsuario().getNombre() + " " + entitySave.getUsuario().getApellido());
            }
        } catch (Exception e) {
            log.warn("No se pudo cargar vehículo o conductor del combustible ID {}: {}", entitySave.getIdCombustible(), e.getMessage());
        }
        return objDTO;
    }

    /** Enlaza la carga con una gasolinera del catalogo y deja "estacion" con su nombre. */
    private void aplicarGasolinera(CombustibleEntity entidad, CombustibleDTO dto) {
        if (gasolineraRepo == null || dto.getFkGasolinera() == null) return;
        ApiFleetManager.FleetManager.Gasolinera.Entity.GasolineraEntity g = gasolineraRepo.findById(dto.getFkGasolinera())
                .orElseThrow(() -> new ResourceNotFoundException("Gasolinera no encontrada con ID: " + dto.getFkGasolinera()));
        entidad.setGasolinera(g);
        entidad.setEstacion(g.getNombre());
    }

    public CombustibleEntity convertirAEntity(@Valid CombustibleDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        CombustibleEntity objEntity = new CombustibleEntity();
        objEntity.setGalonestotales(jsonData.getGalonestotales());
        objEntity.setFechacarga(jsonData.getFechacarga() != null ? jsonData.getFechacarga() : new Date());
        objEntity.setCosto(jsonData.getCosto());
        objEntity.setImagenfactura(jsonData.getImagenfactura());
        objEntity.setTipocombustible(jsonData.getTipocombustible());
        objEntity.setEstado(jsonData.getEstado() != null ? jsonData.getEstado() : "Aprobado");
        objEntity.setMotivoRechazo(jsonData.getMotivoRechazo());
        objEntity.setEstacion(jsonData.getEstacion());
        aplicarGasolinera(objEntity, jsonData);

        if (jsonData.getFkVehiculo() != null) {
            objEntity.setVehiculo(vehiculoRepo.getReferenceById(jsonData.getFkVehiculo()));
        }
        if (jsonData.getFkUsuario() != null) {
            objEntity.setUsuario(usuarioRepo.getReferenceById(jsonData.getFkUsuario()));
        }
        return objEntity;
    }

    @Transactional(readOnly = true)
    public List<CombustibleDTO> listarTodos() {
        List<CombustibleEntity> entidades = repo.findAll();
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CombustibleDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de combustible no encontrado con ID: " + id));
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        CombustibleEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de combustible no encontrado para eliminar con ID: " + id));
        if (entidad.getImagenfacturaPublicId() != null) {
            try {
                cloudinaryService.deleteImage(entidad.getImagenfacturaPublicId());
            } catch(java.io.IOException ignored) {}
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public CombustibleDTO actualizarInfo(Integer id, @Valid CombustibleDTO dto, MultipartFile foto) throws java.io.IOException {
        CombustibleEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de combustible no encontrado para actualizar con ID: " + id));

        entidad.setGalonestotales(dto.getGalonestotales());
        if (dto.getFechacarga() != null) {
            entidad.setFechacarga(dto.getFechacarga());
        }
        entidad.setCosto(dto.getCosto());
        entidad.setImagenfactura(dto.getImagenfactura());
        entidad.setTipocombustible(dto.getTipocombustible());
        if (dto.getEstado() != null) entidad.setEstado(dto.getEstado());
        entidad.setMotivoRechazo(dto.getMotivoRechazo());
        entidad.setEstacion(dto.getEstacion());
        aplicarGasolinera(entidad, dto);
        
        if (foto != null && !foto.isEmpty()) {
            if (entidad.getImagenfacturaPublicId() != null) {
                try {
                    cloudinaryService.deleteImage(entidad.getImagenfacturaPublicId());
                } catch(java.io.IOException ignored) {}
            }
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "combustibles");
            entidad.setImagenfactura(uploadResult.get("url"));
            entidad.setImagenfacturaPublicId(uploadResult.get("public_id"));
        }
        
        if (dto.getTipocombustible() != null) {
            entidad.setTipocombustible(dto.getTipocombustible());
        }
        if (dto.getFkVehiculo() != null) {
            entidad.setVehiculo(vehiculoRepo.getReferenceById(dto.getFkVehiculo()));
        }
        if (dto.getFkUsuario() != null) {
            entidad.setUsuario(usuarioRepo.getReferenceById(dto.getFkUsuario()));
        }
        if (dto.getMotivoRechazo() != null) {
            entidad.setMotivoRechazo(dto.getMotivoRechazo());
        }
        if (dto.getEstado() != null) {
            entidad.setEstado(dto.getEstado());
        }
        validarTipoCombustibleVehiculo(entidad.getVehiculo(), entidad.getTipocombustible());
        CombustibleEntity datosGuardados = repo.save(entidad);
        if (entidad.getVehiculo() != null && dto.getKilometrajeVehiculo() != null && dto.getKilometrajeVehiculo() > 0) {
            try {
                ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity v = entidad.getVehiculo();
                if (v.getKilometraje() == null || dto.getKilometrajeVehiculo() >= v.getKilometraje()) {
                    v.setKilometraje(dto.getKilometrajeVehiculo());
                    vehiculoRepo.save(v);
                }
            } catch (Exception ignored) {}
        }
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public CombustibleDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        CombustibleEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de combustible no encontrado para actualizar con ID: " + id));

        if (campos.containsKey("galonestotales") && campos.get("galonestotales") != null) {
            entidad.setGalonestotales(Double.valueOf(campos.get("galonestotales").toString()));
        }
        if (campos.containsKey("costo") && campos.get("costo") != null) {
            entidad.setCosto(Double.valueOf(campos.get("costo").toString()));
        }
        if (campos.containsKey("imagenfactura") && campos.get("imagenfactura") != null) {
            entidad.setImagenfactura((String) campos.get("imagenfactura"));
        }
        if (campos.containsKey("tipocombustible") && campos.get("tipocombustible") != null) {
            entidad.setTipocombustible(campos.get("tipocombustible").toString());
        }
        if (campos.containsKey("fkVehiculo")) {
            entidad.setVehiculo(vehiculoRepo.getReferenceById((Integer) campos.get("fkVehiculo")));
        }
        if (campos.containsKey("fkUsuario")) {
            entidad.setUsuario(usuarioRepo.getReferenceById((Integer) campos.get("fkUsuario")));
        }
        if (campos.containsKey("motivoRechazo")) {
            Object valorMotivo = campos.get("motivoRechazo");
            entidad.setMotivoRechazo(valorMotivo != null ? valorMotivo.toString() : null);
        }
        if (campos.containsKey("estado") && campos.get("estado") != null) {
            String nuevoEstado = campos.get("estado").toString();
            if (!"Aprobado".equals(nuevoEstado) && !"Pendiente".equals(nuevoEstado) && !"Rechazado".equals(nuevoEstado)) {
                throw new IllegalArgumentException("El estado debe ser 'Aprobado', 'Pendiente' o 'Rechazado'");
            }
            validarEstadoRechazo(nuevoEstado, entidad.getMotivoRechazo());
            entidad.setEstado(nuevoEstado);
        }
        if (campos.containsKey("tipocombustible") || campos.containsKey("fkVehiculo")) {
            validarTipoCombustibleVehiculo(entidad.getVehiculo(), entidad.getTipocombustible());
        }

        CombustibleEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    /**
     * El conductor corrige los galones de una de sus propias cargas. El costo pagado no cambia.
     * Se avisa al Administrador y al Tecnico de Mantenimiento con el valor anterior y el nuevo.
     */
    @Transactional
    public CombustibleDTO editarGalonajeConductor(Integer id, ApiFleetManager.FleetManager.Notificacion.DTO.EdicionGalonajeDTO dto, String correo) {
        CombustibleEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de combustible no encontrado con ID: " + id));
        ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity conductor = notificacionService.usuarioPorCorreo(correo);
        if (entidad.getUsuario() == null || !entidad.getUsuario().getIdUsuario().equals(conductor.getIdUsuario())) {
            throw new org.springframework.security.access.AccessDeniedException("Solo puedes editar tus propias cargas de combustible");
        }
        if ("Rechazado".equalsIgnoreCase(entidad.getEstado())) {
            throw new IllegalArgumentException("No se puede editar una carga rechazada");
        }
        double anterior = entidad.getGalonestotales() == null ? 0 : entidad.getGalonestotales();
        double nuevo = Math.round(dto.getGalones() * 100.0) / 100.0;
        if (Math.abs(anterior - nuevo) < 0.005) {
            throw new IllegalArgumentException("El galonaje nuevo es igual al registrado");
        }
        entidad.setGalonestotales(nuevo);
        CombustibleEntity guardado = repo.save(entidad);

        String placa = entidad.getVehiculo() != null ? entidad.getVehiculo().getPlaca() : null;
        String fecha = entidad.getFechacarga() != null
                ? new java.text.SimpleDateFormat("dd/MM/yyyy").format(entidad.getFechacarga()) : null;
        StringBuilder detalle = new StringBuilder();
        if (entidad.getEstacion() != null && !entidad.getEstacion().isBlank()) detalle.append(entidad.getEstacion());
        if (fecha != null) detalle.append(detalle.length() > 0 ? ", " : "").append(fecha);
        if (placa != null) detalle.append(detalle.length() > 0 ? ", " : "").append("vehículo ").append(placa);

        String mensaje = String.format(java.util.Locale.US,
                "%s cambió el galonaje de la carga #%d%s: de %.2f gal a %.2f gal.",
                ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService.nombreCompleto(conductor),
                entidad.getIdCombustible(),
                detalle.length() > 0 ? " (" + detalle + ")" : "",
                anterior, nuevo);
        if (dto.getMotivo() != null && !dto.getMotivo().isBlank()) {
            mensaje += " Motivo: " + dto.getMotivo().trim();
        }
        notificacionService.notificarGestion(
                ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService.TIPO_EDICION_GALONAJE,
                "Galonaje editado por conductor", mensaje);
        return convertirADTO(guardado);
    }

    private void validarEstadoRechazo(String estado, String motivoRechazo) {
        if ("Rechazado".equals(estado) && (motivoRechazo == null || motivoRechazo.isBlank())) {
            throw new IllegalArgumentException("El motivo de rechazo es obligatorio cuando el estado es 'Rechazado'");
        }
    }
}

