package Api.Cocesna.Sitio.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Sitio.DTO.SitioDTO;
import Api.Cocesna.Sitio.Entity.SitioEntity;
import Api.Cocesna.Sitio.Repository.SitioRepository;
import Api.Cocesna.Uso.Repository.UsoVehiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** Catalogo de sitios (destinos) fijos. Sin mapa: solo nombre, activo/inactivo. */
@Service
@Transactional(readOnly = true)
public class SitioService {

    private final SitioRepository repo;
    private final UsoVehiculoRepository usoRepo;

    public SitioService(SitioRepository repo, UsoVehiculoRepository usoRepo) {
        this.repo = repo;
        this.usoRepo = usoRepo;
    }

    public List<SitioDTO> listar(boolean soloActivos) {
        List<SitioEntity> lista = soloActivos ? repo.findByActivoOrderByNombreAsc(1) : repo.findAllByOrderByNombreAsc();
        return lista.stream().map(this::aDTO).collect(Collectors.toList());
    }

    @Transactional
    public SitioDTO crear(SitioDTO dto) {
        String nombre = limpiar(dto.getNombre());
        if (repo.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe un sitio con el nombre \"" + nombre + "\"");
        }
        SitioEntity s = new SitioEntity();
        s.setNombre(nombre);
        s.setActivo(dto.getActivo() == null || dto.getActivo() ? 1 : 0);
        aplicarReporte(s, dto);
        return aDTO(repo.save(s));
    }

    @Transactional
    public SitioDTO actualizar(Integer id, SitioDTO dto) {
        SitioEntity s = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sitio no encontrado con ID: " + id));
        String nombre = limpiar(dto.getNombre());
        if (!nombre.equalsIgnoreCase(s.getNombre()) && repo.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe un sitio con el nombre \"" + nombre + "\"");
        }
        s.setNombre(nombre);
        if (dto.getActivo() != null) s.setActivo(dto.getActivo() ? 1 : 0);
        aplicarReporte(s, dto);
        return aDTO(repo.save(s));
    }

    @Transactional
    public void eliminar(Integer id) {
        SitioEntity s = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sitio no encontrado con ID: " + id));
        if (usoRepo.existsBySitio_IdSitio(id)) {
            throw new IllegalArgumentException("Este sitio ya tiene usos registrados. Desactívalo en lugar de eliminarlo.");
        }
        repo.delete(s);
    }

    /** Datos del reporte de combustible / SAP; vacio equivale a "sin dato". */
    private void aplicarReporte(SitioEntity s, SitioDTO dto) {
        s.setCuentaContable(vacioANulo(dto.getCuentaContable()));
        s.setCentroCosto(vacioANulo(dto.getCentroCosto()));
        s.setHojaReporte(vacioANulo(dto.getHojaReporte()));
        s.setOrdenReporte(dto.getOrdenReporte());
    }

    private String vacioANulo(String texto) {
        String t = limpiar(texto);
        return t.isEmpty() ? null : t;
    }

    private String limpiar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }

    private SitioDTO aDTO(SitioEntity s) {
        SitioDTO dto = new SitioDTO();
        dto.setIdSitio(s.getIdSitio());
        dto.setNombre(s.getNombre());
        dto.setActivo(s.getActivo() != null && s.getActivo() == 1);
        dto.setCuentaContable(s.getCuentaContable());
        dto.setCentroCosto(s.getCentroCosto());
        dto.setHojaReporte(s.getHojaReporte());
        dto.setOrdenReporte(s.getOrdenReporte());
        return dto;
    }
}
