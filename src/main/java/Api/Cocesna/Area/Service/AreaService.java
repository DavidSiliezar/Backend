package Api.Cocesna.Area.Service;

import Api.Cocesna.Area.DTO.AreaDTO;
import Api.Cocesna.Area.Entity.AreaEntity;
import Api.Cocesna.Area.Repository.AreaRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** Areas de la empresa. Alta, edicion y baja: solo Administrador (lo exige el controlador). */
@Service
@Transactional(readOnly = true)
public class AreaService {

    private final AreaRepository repo;
    private final VehiculoRepository vehiculoRepo;

    public AreaService(AreaRepository repo, VehiculoRepository vehiculoRepo) {
        this.repo = repo;
        this.vehiculoRepo = vehiculoRepo;
    }

    public List<AreaDTO> listar(boolean soloActivas) {
        List<AreaEntity> lista = soloActivas ? repo.findByActivoOrderByNombreAsc(1) : repo.findAllByOrderByNombreAsc();
        return lista.stream().map(this::aDTO).collect(Collectors.toList());
    }

    @Transactional
    public AreaDTO crear(AreaDTO dto) {
        String nombre = limpiar(dto.getNombre());
        if (repo.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe un area con el nombre \"" + nombre + "\"");
        }
        AreaEntity a = new AreaEntity();
        aplicar(a, dto, nombre);
        a.setActivo(dto.getActivo() == null || dto.getActivo() ? 1 : 0);
        return aDTO(repo.save(a));
    }

    @Transactional
    public AreaDTO actualizar(Integer id, AreaDTO dto) {
        AreaEntity a = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Area no encontrada con ID: " + id));
        String nombre = limpiar(dto.getNombre());
        if (!nombre.equalsIgnoreCase(a.getNombre()) && repo.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe un area con el nombre \"" + nombre + "\"");
        }
        aplicar(a, dto, nombre);
        if (dto.getActivo() != null) a.setActivo(dto.getActivo() ? 1 : 0);
        return aDTO(repo.save(a));
    }

    @Transactional
    public void eliminar(Integer id) {
        AreaEntity a = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Area no encontrada con ID: " + id));
        if (vehiculoRepo.countByArea_IdArea(id) > 0) {
            throw new IllegalArgumentException("Esta area tiene vehiculos asignados. Desactivala en lugar de eliminarla.");
        }
        repo.delete(a);
    }

    private void aplicar(AreaEntity a, AreaDTO dto, String nombre) {
        a.setNombre(nombre);
        a.setSiglas(vacioANulo(dto.getSiglas()) == null ? null : limpiar(dto.getSiglas()).toUpperCase());
        a.setEncargado(vacioANulo(dto.getEncargado()));
    }

    private String limpiar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }

    private String vacioANulo(String texto) {
        String t = limpiar(texto);
        return t.isEmpty() ? null : t;
    }

    private AreaDTO aDTO(AreaEntity a) {
        AreaDTO d = new AreaDTO();
        d.setIdArea(a.getIdArea());
        d.setNombre(a.getNombre());
        d.setSiglas(a.getSiglas());
        d.setEncargado(a.getEncargado());
        d.setActivo(a.getActivo() != null && a.getActivo() == 1);
        d.setTotalVehiculos(vehiculoRepo.countByArea_IdArea(a.getIdArea()));
        return d;
    }
}
