package Api.Cocesna.Combustible.Service;

import Api.Cocesna.Config.CloudinaryService;
import org.springframework.web.multipart.MultipartFile;
import Api.Cocesna.Combustible.DTO.CombustibleDTO;
import Api.Cocesna.Combustible.Entity.CombustibleEntity;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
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
    private final Api.Cocesna.Vehiculo.Repository.VehiculoRepository vehiculoRepo;
    private final Api.Cocesna.Usuario.Repository.UsuarioRepository usuarioRepo;
    private final CloudinaryService cloudinaryService;
    private final Api.Cocesna.Notificacion.Service.NotificacionService notificacionService;
    private final Api.Cocesna.Vale.Repository.SolicitudValeRepository valeRepo;

    public CombustibleService(CombustibleRepository repo,
                              Api.Cocesna.Vehiculo.Repository.VehiculoRepository vehiculoRepo,
                              Api.Cocesna.Usuario.Repository.UsuarioRepository usuarioRepo,
                              CloudinaryService cloudinaryService,
                              Api.Cocesna.Notificacion.Service.NotificacionService notificacionService,
                              Api.Cocesna.Vale.Repository.SolicitudValeRepository valeRepo) {
        this.valeRepo = valeRepo;
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
        this.usuarioRepo = usuarioRepo;
        this.cloudinaryService = cloudinaryService;
        this.notificacionService = notificacionService;
    }

    /** Saldo en $ de vales aprobados que la placa todavia no ha cargado. */
    @Transactional(readOnly = true)
    public double saldoVales(Integer idVehiculo) {
        if (idVehiculo == null) return 0;
        java.util.Date desde = valeRepo.primeraAprobacion(idVehiculo);
        if (desde == null) return 0;
        java.math.BigDecimal aprobado = valeRepo.aprobadoPorVehiculo(idVehiculo);
        Double gastado = repo.gastadoDesde(idVehiculo, desde);
        double saldo = (aprobado == null ? 0 : aprobado.doubleValue()) - (gastado == null ? 0 : gastado);
        return Math.max(0, Math.round(saldo * 100.0) / 100.0);
    }

    private void validarSaldoVales(Integer idVehiculo, Double costo) {
        if (idVehiculo == null || costo == null || costo <= 0) return;
        double saldo = saldoVales(idVehiculo);
        if (costo > saldo + 1e-6) {
            throw new IllegalArgumentException("La carga de $" + costo + " excede el saldo de vales aprobados de la placa ($" + saldo + "). Solicita más vales o reduce el monto");
        }
    }

    public static final String ESTACION_POR_DEFECTO = "Servicentro Puma Ilopango";

    /** Las cargas se pagan con vales de $5, $10 y $20: el monto debe poder formarse con ellos (multiplo de $5). */
    private void validarMontoEnVales(Double costo) {
        if (costo == null || costo <= 0) return;
        double resto = Math.abs(costo / 5.0 - Math.rint(costo / 5.0));
        if (resto > 1e-6) {
            throw new IllegalArgumentException("El monto debe ser múltiplo de $5, porque la carga se paga con vales de $5, $10 y $20");
        }
    }

    private void validarTipoCombustibleVehiculo(Api.Cocesna.Vehiculo.Entity.VehiculoEntity vehiculo, String tipoCarga) {
        if (vehiculo == null || tipoCarga == null || tipoCarga.isBlank()) {
            return;
        }
        String tipoVehiculo = vehiculo.getTipocombustible();
        if (tipoVehiculo == null || tipoVehiculo.isBlank()) {
            return;
        }
        boolean esDieselVehiculo = "Diésel".equalsIgnoreCase(tipoVehiculo.trim()) || "Diesel".equalsIgnoreCase(tipoVehiculo.trim());
        boolean valido = esDieselVehiculo
                ? ("Diésel".equalsIgnoreCase(tipoCarga.trim()) || "Diesel".equalsIgnoreCase(tipoCarga.trim()))
                : ("Gasolina Regular".equalsIgnoreCase(tipoCarga.trim()) || "Gasolina Súper".equalsIgnoreCase(tipoCarga.trim()) || "Gasolina Super".equalsIgnoreCase(tipoCarga.trim()));
        if (!valido) {
            throw new IllegalArgumentException("El vehículo " + vehiculo.getPlaca() + " utiliza " + tipoVehiculo + " y no admite cargas de " + tipoCarga);
        }
    }

    @Transactional
    public CombustibleDTO insertarDatos(@Valid CombustibleDTO jsonData, MultipartFile foto) throws java.io.IOException {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        validarMontoEnVales(jsonData.getCosto());
        validarSaldoVales(jsonData.getFkVehiculo(), jsonData.getCosto());
        CombustibleEntity entity = convertirAEntity(jsonData);
        entity.setEstacion(ESTACION_POR_DEFECTO);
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
                Api.Cocesna.Vehiculo.Entity.VehiculoEntity v = entity.getVehiculo();
                if (v.getKilometraje() == null || jsonData.getKilometrajeVehiculo() >= v.getKilometraje()) {
                    v.setKilometraje(jsonData.getKilometrajeVehiculo());
                    vehiculoRepo.save(v);
                }
            } catch (Exception ignored) {}
        }
        return convertirADTO(entitySave);
    }

    public CombustibleDTO convertirADTO(CombustibleEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        CombustibleDTO objDTO = new CombustibleDTO();
        objDTO.setIdCombustible(entitySave.getIdCombustible());
        objDTO.setFechacarga(entitySave.getFechacarga());
        objDTO.setCosto(entitySave.getCosto());
        objDTO.setImagenfactura(entitySave.getImagenfactura());
        objDTO.setTipocombustible(entitySave.getTipocombustible());
        objDTO.setEstado(entitySave.getEstado());
        objDTO.setMotivoRechazo(entitySave.getMotivoRechazo());
        objDTO.setEstacion(entitySave.getEstacion());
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

    public CombustibleEntity convertirAEntity(@Valid CombustibleDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        CombustibleEntity objEntity = new CombustibleEntity();
        objEntity.setFechacarga(jsonData.getFechacarga() != null ? jsonData.getFechacarga() : new Date());
        objEntity.setCosto(jsonData.getCosto());
        objEntity.setImagenfactura(jsonData.getImagenfactura());
        objEntity.setTipocombustible(jsonData.getTipocombustible());
        objEntity.setEstado(jsonData.getEstado() != null ? jsonData.getEstado() : "Aprobado");
        objEntity.setMotivoRechazo(jsonData.getMotivoRechazo());
        objEntity.setEstacion(jsonData.getEstacion());
        if (jsonData.getKilometrajeVehiculo() != null && jsonData.getKilometrajeVehiculo() > 0) {
            objEntity.setKmOdometro(jsonData.getKilometrajeVehiculo());
        }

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

        if (dto.getFechacarga() != null) {
            entidad.setFechacarga(dto.getFechacarga());
        }
        entidad.setCosto(dto.getCosto());
        entidad.setImagenfactura(dto.getImagenfactura());
        entidad.setTipocombustible(dto.getTipocombustible());
        if (dto.getEstado() != null) entidad.setEstado(dto.getEstado());
        entidad.setMotivoRechazo(dto.getMotivoRechazo());
        entidad.setEstacion(ESTACION_POR_DEFECTO);
        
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
                Api.Cocesna.Vehiculo.Entity.VehiculoEntity v = entidad.getVehiculo();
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

    private void validarEstadoRechazo(String estado, String motivoRechazo) {
        if ("Rechazado".equals(estado) && (motivoRechazo == null || motivoRechazo.isBlank())) {
            throw new IllegalArgumentException("El motivo de rechazo es obligatorio cuando el estado es 'Rechazado'");
        }
    }
}
