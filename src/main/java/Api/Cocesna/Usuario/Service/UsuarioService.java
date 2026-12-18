package Api.Cocesna.Usuario.Service;

import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Email.EmailService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Pais.PaisCentroamerica;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Rol.Repository.RolRepository;
import Api.Cocesna.Security.PasswordValidator;
import Api.Cocesna.Usuario.DTO.UsuarioDTO;
import Api.Cocesna.Usuario.InterfacesWeb;
import Api.Cocesna.Usuario.TipoPersonal;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional(readOnly = true)
public class UsuarioService {

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private final UsuarioRepository repo;
    private final RolRepository rolRepo;
    private final PasswordEncoder passwordEncoder;
    private final Api.Cocesna.Config.CloudinaryService cloudinaryService;
    private final EmailService emailService;
    private final AccidenteRepository accidenteRepo;
    private final CombustibleRepository combustibleRepo;
    private final RegistromantenimientoRepository mantenimientoRepo;

    public UsuarioService(UsuarioRepository repo, RolRepository rolRepo, PasswordEncoder passwordEncoder, Api.Cocesna.Config.CloudinaryService cloudinaryService) {
        this(repo, rolRepo, passwordEncoder, cloudinaryService, null, null, null, null);
    }

    @Autowired
    public UsuarioService(UsuarioRepository repo,
                          RolRepository rolRepo,
                          PasswordEncoder passwordEncoder,
                          Api.Cocesna.Config.CloudinaryService cloudinaryService,
                          @Autowired(required = false) EmailService emailService,
                          @Autowired(required = false) AccidenteRepository accidenteRepo,
                          @Autowired(required = false) CombustibleRepository combustibleRepo,
                          @Autowired(required = false) RegistromantenimientoRepository mantenimientoRepo) {
        this.repo = repo;
        this.rolRepo = rolRepo;
        this.passwordEncoder = passwordEncoder;
        this.cloudinaryService = cloudinaryService;
        this.emailService = emailService;
        this.accidenteRepo = accidenteRepo;
        this.combustibleRepo = combustibleRepo;
        this.mantenimientoRepo = mantenimientoRepo;
    }

    @Transactional
    public UsuarioDTO insertarDatos(@Valid UsuarioDTO jsonData, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        if (jsonData == null) {
            throw new IllegalArgumentException("El dato no puede ser nulo");
        }
        validarIdentidad(jsonData);
        UsuarioEntity entity = convertirAEntity(jsonData);
        aplicarInterfaces(entity, jsonData.getInterfaces());
        if (jsonData.getPasswordhash() != null && !jsonData.getPasswordhash().isBlank()) {
            if (!jsonData.getPasswordhash().startsWith("$argon2")) {
                PasswordValidator.validate(jsonData.getPasswordhash());
            }
            entity.setPasswordhash(passwordEncoder.encode(jsonData.getPasswordhash()));
        }

        if (foto != null && !foto.isEmpty()) {
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "usuarios");
            entity.setImagen(uploadResult.get("url"));
            entity.setImagenPublicId(uploadResult.get("public_id"));
        }

        UsuarioEntity entitySave = repo.save(entity);
        return convertirADTO(entitySave);
    }

    public UsuarioDTO convertirADTO(UsuarioEntity entitySave) {
        if (entitySave == null) throw new Api.Cocesna.Exception.ResourceNotFoundException("Error al guardar la entidad, el resultado es nulo");
        UsuarioDTO objDTO = new UsuarioDTO();
        objDTO.setIdUsuario(entitySave.getIdUsuario());
        objDTO.setNombre(entitySave.getNombre());
        objDTO.setApellido(entitySave.getApellido());
        objDTO.setCarnet(entitySave.getCarnet());
        objDTO.setDui(entitySave.getDui());
        objDTO.setTelefono(entitySave.getTelefono());
        objDTO.setPais(entitySave.getPais() != null ? entitySave.getPais() : PaisCentroamerica.POR_DEFECTO.name());
        objDTO.setCorreo(entitySave.getCorreo());
        objDTO.setPasswordhash(entitySave.getPasswordhash());
        objDTO.setImagen(entitySave.getImagen());
        objDTO.setImagenPublicId(entitySave.getImagenPublicId());
        objDTO.setTipoPersonal(entitySave.getTipoPersonal());
        objDTO.setActivo(entitySave.getActivo() == null || entitySave.getActivo() != 0);
        objDTO.setFechaBaja(entitySave.getFechaBaja());
        objDTO.setMotivoBaja(entitySave.getMotivoBaja());
        if (entitySave.getRol() != null) {
            objDTO.setFkRol(entitySave.getRol().getIdRol());
            objDTO.setNombreRol(entitySave.getRol().getNombrerol());
        }
        objDTO.setInterfaces(InterfacesWeb.efectivas(objDTO.getNombreRol(), entitySave.getInterfaces()));
        return objDTO;
    }

    /**
     * Iniciales al editar. Vacias: se generan del nombre. Igual a las actuales: si eran las automaticas (o un carnet
     * viejo con numeros) se recalculan con el nombre nuevo; si las escribio el administrador se conservan.
     * Distintas: las escribio el administrador.
     */
    private String inicialesAlActualizar(UsuarioEntity actual, String nombre, String apellido, String enviadas, boolean vacioRegenera) {
        String actuales = actual.getCarnet();
        String limpias = Api.Cocesna.Usuario.InicialesAeronauticas.limpiar(enviadas);
        String nuevas = Api.Cocesna.Usuario.InicialesAeronauticas.generar(nombre, apellido);
        if (limpias == null) {
            if (vacioRegenera) return nuevas;
            limpias = actuales;
        }
        if (limpias != null && limpias.equalsIgnoreCase(actuales)) {
            boolean automaticas = Api.Cocesna.Usuario.InicialesAeronauticas.esCarnetViejo(actuales)
                    || actuales.equalsIgnoreCase(Api.Cocesna.Usuario.InicialesAeronauticas.generar(actual.getNombre(), actual.getApellido()));
            return automaticas ? nuevas : actuales;
        }
        return limpias;
    }

    private void validarIdentidad(UsuarioDTO dto) {
        PaisCentroamerica pais = PaisCentroamerica.desdeCodigo(dto.getPais());
        pais.validarDocumento(dto.getDui());
        pais.validarTelefono(dto.getTelefono());
    }

    public UsuarioEntity convertirAEntity(@Valid UsuarioDTO jsonData) {
        if (jsonData == null) throw new IllegalArgumentException("El dato proporcionado no puede ser nulo");
        UsuarioEntity objEntity = new UsuarioEntity();
        objEntity.setNombre(jsonData.getNombre());
        objEntity.setApellido(jsonData.getApellido());
        String iniciales = Api.Cocesna.Usuario.InicialesAeronauticas.limpiar(jsonData.getCarnet());
        objEntity.setCarnet(iniciales != null ? iniciales
                : Api.Cocesna.Usuario.InicialesAeronauticas.generar(jsonData.getNombre(), jsonData.getApellido()));
        objEntity.setDui(jsonData.getDui());
        objEntity.setTelefono(jsonData.getTelefono());
        objEntity.setPais(PaisCentroamerica.desdeCodigo(jsonData.getPais()).name());
        objEntity.setCorreo(jsonData.getCorreo());
        objEntity.setPasswordhash(jsonData.getPasswordhash());
        objEntity.setImagen(jsonData.getImagen());
        objEntity.setImagenPublicId(jsonData.getImagenPublicId());
        objEntity.setTipoPersonal(TipoPersonal.normalizar(jsonData.getTipoPersonal()));
        if (jsonData.getFkRol() != null) {
            objEntity.setRol(rolRepo.getReferenceById(jsonData.getFkRol()));
        }
        return objEntity;
    }

    public org.springframework.data.domain.Page<UsuarioDTO> listarTodos(int page, int size, String sort) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by(sort));
        org.springframework.data.domain.Page<UsuarioEntity> entidades = repo.findAll(pageable);
        return entidades.map(this::convertirADTO);
    }

    public UsuarioDTO buscarPorId(Integer id) {
        return repo.findById(id)
                .map(this::convertirADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));
    }

    public List<UsuarioDTO> buscarPorNombre(String nombre) {
        List<UsuarioEntity> entidades = repo.findByNombre(nombre);
        if (entidades.isEmpty()) {
            throw new ResourceNotFoundException("No se encontraron usuarios con el nombre: " + nombre);
        }
        return entidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public boolean eliminarInfo(Integer id) {
        return eliminarInfo(id, null);
    }

    @Transactional
    public boolean eliminarInfo(Integer id, String claveAdmin) {
        UsuarioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado para eliminar con ID: " + id));

        boolean esAdmin = entidad.getRol() != null && (
                "Administrador".equalsIgnoreCase(entidad.getRol().getNombrerol()) ||
                Integer.valueOf(1).equals(entidad.getRol().getIdRol())
        );

        if (esAdmin) {
            if (claveAdmin == null || claveAdmin.isBlank()) {
                throw new IllegalArgumentException("Se requiere ingresar la contraseña de este administrador para poder eliminarlo.");
            }
            String hashGuardado = entidad.getPasswordhash();
            boolean claveValida = false;
            if (hashGuardado != null && !hashGuardado.isBlank()) {
                if (hashGuardado.startsWith("$argon2") || hashGuardado.startsWith("$2a$") || hashGuardado.startsWith("$2b$")) {
                    claveValida = passwordEncoder.matches(claveAdmin, hashGuardado);
                } else {
                    claveValida = claveAdmin.equals(hashGuardado);
                }
            }
            if (!claveValida) {
                throw new IllegalArgumentException("La contraseña ingresada no coincide con la de este administrador.");
            }
        }

        try {
            if (entidad.getImagenPublicId() != null) {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            }
        } catch (java.io.IOException e) {
            log.error("Error al eliminar imagen de Cloudinary", e);
        }

        if (mantenimientoRepo != null) {
            mantenimientoRepo.desvincularAccidentesPorUsuarioId(id);
        }
        if (accidenteRepo != null) {
            accidenteRepo.deleteByUsuarioId(id);
        }
        if (combustibleRepo != null) {
            combustibleRepo.deleteByUsuarioId(id);
        }
        repo.deleteById(id);
        return true;
    }

    @Transactional
    public UsuarioDTO actualizarInfo(Integer id, @Valid UsuarioDTO dto, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        UsuarioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado para actualizar con ID: " + id));

        if (dto.getPais() == null || dto.getPais().isBlank()) {
            dto.setPais(entidad.getPais());
        }
        validarIdentidad(dto);

        entidad.setCarnet(inicialesAlActualizar(entidad, dto.getNombre(), dto.getApellido(), dto.getCarnet(), true));
        entidad.setNombre(dto.getNombre());
        entidad.setApellido(dto.getApellido());
        entidad.setDui(dto.getDui());
        entidad.setTelefono(dto.getTelefono());
        entidad.setPais(PaisCentroamerica.desdeCodigo(dto.getPais()).name());
        entidad.setCorreo(dto.getCorreo());
        // null = el cliente no lo mando (se conserva); "" = quitar el tipo
        if (dto.getTipoPersonal() != null) entidad.setTipoPersonal(TipoPersonal.normalizar(dto.getTipoPersonal()));

        if (dto.getPasswordhash() != null && !dto.getPasswordhash().isBlank()) {
            if (!dto.getPasswordhash().startsWith("$argon2")) {
                PasswordValidator.validate(dto.getPasswordhash());
                entidad.setPasswordhash(passwordEncoder.encode(dto.getPasswordhash()));
            }
        }

        if (dto.getFkRol() != null) {
            cambiarRol(entidad, dto.getFkRol());
        }

        if (foto != null && !foto.isEmpty()) {
            if (entidad.getImagenPublicId() != null) {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            }
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "usuarios");
            entidad.setImagen(uploadResult.get("url"));
            entidad.setImagenPublicId(uploadResult.get("public_id"));
        }

        UsuarioEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    /** Fija las pantallas web habilitadas de un trabajador. El Administrador siempre las tiene todas. */
    @Transactional
    public UsuarioDTO actualizarInterfaces(Integer id, java.util.List<String> claves) {
        UsuarioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));
        aplicarInterfaces(entidad, claves);
        return convertirADTO(repo.save(entidad));
    }


    /**
     * Cambia el rol. Si pasa a Administrador queda con acceso total (la lista de interfaces era de tecnico);
     * si deja de serlo, se limpia para que reciba las del tecnico por defecto.
     */
    private void cambiarRol(UsuarioEntity entidad, Integer fkRol) {
        String anterior = entidad.getRol() == null ? null : entidad.getRol().getNombrerol();
        entidad.setRol(rolRepo.getReferenceById(fkRol));
        String nuevo = rolRepo.findById(fkRol).map(r -> r.getNombrerol()).orElse(null);
        if (InterfacesWeb.esAdministrador(nuevo) != InterfacesWeb.esAdministrador(anterior)) {
            entidad.setInterfaces(null);
        }
    }
    private void aplicarInterfaces(UsuarioEntity entidad, java.util.List<String> claves) {
        String rol = null;
        if (entidad.getRol() != null) {
            rol = entidad.getRol().getNombrerol();
            if (rol == null && entidad.getRol().getIdRol() != null) {
                rol = rolRepo.findById(entidad.getRol().getIdRol()).map(r -> r.getNombrerol()).orElse(null);
            }
        }
        if (InterfacesWeb.esAdministrador(rol)) {
            // null = acceso total; si otro administrador lo restringe se guarda su lista (con lectura/edicion)
            entidad.setInterfaces(InterfacesWeb.serializar(InterfacesWeb.validarAdministrador(claves)));
            return;
        }
        entidad.setInterfaces(InterfacesWeb.serializar(InterfacesWeb.validar(claves)));
    }

    /**
     * Da de baja (activo = false) o reactiva una cuenta SIN borrarla: se conserva el registro del trabajador.
     * Una cuenta inactiva no puede iniciar sesion y su sesion actual deja de ser valida.
     */
    @Transactional
    public UsuarioDTO cambiarEstado(Integer id, boolean activo, String motivo, String correoActor) {
        UsuarioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));
        boolean estabaActivo = entidad.getActivo() == null || entidad.getActivo() != 0;

        if (!activo && estabaActivo) {
            if (correoActor != null && correoActor.equalsIgnoreCase(entidad.getCorreo())) {
                throw new IllegalArgumentException("No puedes desactivar tu propia cuenta.");
            }
            boolean esAdmin = entidad.getRol() != null && InterfacesWeb.esAdministrador(entidad.getRol().getNombrerol());
            if (esAdmin && repo.countByRol_NombrerolIgnoreCaseAndActivo("Administrador", 1) <= 1) {
                throw new IllegalArgumentException("No se puede desactivar al único administrador activo.");
            }
            String m = motivo == null ? "" : motivo.trim();
            if (m.length() > 300) m = m.substring(0, 300);
            entidad.setActivo(0);
            entidad.setFechaBaja(new java.util.Date());
            entidad.setMotivoBaja(m.isEmpty() ? null : m);
        } else if (activo && !estabaActivo) {
            entidad.setActivo(1);
            entidad.setFechaBaja(null);
            entidad.setMotivoBaja(null);
        }
        return convertirADTO(repo.save(entidad));
    }

    @Transactional
    public UsuarioDTO actualizarFoto(Integer id, org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        UsuarioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado para actualizar con ID: " + id));

        if (foto != null && !foto.isEmpty()) {
            if (entidad.getImagenPublicId() != null) {
                cloudinaryService.deleteImage(entidad.getImagenPublicId());
            }
            java.util.Map<String, String> uploadResult = cloudinaryService.uploadImage(foto, "usuarios");
            entidad.setImagen(uploadResult.get("url"));
            entidad.setImagenPublicId(uploadResult.get("public_id"));
        }

        UsuarioEntity datosGuardados = repo.save(entidad);
        return convertirADTO(datosGuardados);
    }

    @Transactional
    public UsuarioDTO actualizarParcial(Integer id, Map<String, Object> campos) {
        UsuarioEntity entidad = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado para actualizar con ID: " + id));

        String telAnterior = entidad.getTelefono();
        String correoAnterior = entidad.getCorreo();
        boolean cambioTelefono = false;
        boolean cambioCorreo = false;
        String nuevoTelefono = null;
        String nuevoCorreo = null;

        if ((campos.get("nombre") != null || campos.get("apellido") != null) && !campos.containsKey("carnet")) {
            String nuevoNombre = campos.get("nombre") != null ? (String) campos.get("nombre") : entidad.getNombre();
            String nuevoApellido = campos.get("apellido") != null ? (String) campos.get("apellido") : entidad.getApellido();
            entidad.setCarnet(inicialesAlActualizar(entidad, nuevoNombre, nuevoApellido, null, false));
        }
        if (campos.containsKey("nombre") && campos.get("nombre") != null) {
            entidad.setNombre((String) campos.get("nombre"));
        }
        if (campos.containsKey("apellido") && campos.get("apellido") != null) {
            entidad.setApellido((String) campos.get("apellido"));
        }
        if (campos.containsKey("telefono") && campos.get("telefono") != null) {
            nuevoTelefono = ((String) campos.get("telefono")).trim();
            PaisCentroamerica.desdeCodigo(entidad.getPais()).validarTelefono(nuevoTelefono);
            if (telAnterior != null && !telAnterior.trim().equals(nuevoTelefono)) {
                cambioTelefono = true;
            }
            entidad.setTelefono(nuevoTelefono);
        }
        if (campos.containsKey("correo") && campos.get("correo") != null) {
            nuevoCorreo = ((String) campos.get("correo")).trim();
            if (correoAnterior != null && !correoAnterior.trim().equalsIgnoreCase(nuevoCorreo)) {
                cambioCorreo = true;
            }
            entidad.setCorreo(nuevoCorreo);
        }
        if (campos.containsKey("passwordhash") && campos.get("passwordhash") != null) {
            String rawPassword = (String) campos.get("passwordhash");
            if (!rawPassword.startsWith("$argon2")) {
                PasswordValidator.validate(rawPassword);
                entidad.setPasswordhash(passwordEncoder.encode(rawPassword));
            }
        }
        if (campos.containsKey("fkRol") && campos.get("fkRol") != null) {
            Integer fkRol = Integer.valueOf(campos.get("fkRol").toString());
            cambiarRol(entidad, fkRol);
        }
        if (campos.containsKey("tipoPersonal")) {
            Object tp = campos.get("tipoPersonal");
            entidad.setTipoPersonal(TipoPersonal.normalizar(tp == null ? null : tp.toString()));
        }

        UsuarioEntity datosGuardados = repo.save(entidad);

        if (emailService != null) {
            if (cambioTelefono) {
                emailService.enviarAlertaCambioTelefono(datosGuardados.getCorreo(), datosGuardados.getNombre(), telAnterior, nuevoTelefono);
            }
            if (cambioCorreo) {
                emailService.enviarAlertaCambioCorreo(correoAnterior, nuevoCorreo, datosGuardados.getNombre());
            }
        }

        return convertirADTO(datosGuardados);
    }
}
