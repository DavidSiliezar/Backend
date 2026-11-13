package Api.Cocesna.Aseguradora.Service;

import Api.Cocesna.Aseguradora.DTO.AseguradoraDTO;
import Api.Cocesna.Aseguradora.Entity.AseguradoraEntity;
import Api.Cocesna.Aseguradora.Repository.AseguradoraRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Solo existe una aseguradora (ACSA, insertada por la migracion 010). Ya no se crea, edita ni elimina desde el
 * sistema: este servicio solo la consulta para vehiculos y accidentes.
 */
@Service
@Transactional(readOnly = true)
public class AseguradoraService {

    private final AseguradoraRepository repo;

    public AseguradoraService(AseguradoraRepository repo) {
        this.repo = repo;
    }

    public List<AseguradoraDTO> listar() {
        return repo.findAllByOrderByNombreAsc().stream().map(AseguradoraService::aDTO).collect(Collectors.toList());
    }

    private static AseguradoraDTO aDTO(AseguradoraEntity e) {
        AseguradoraDTO dto = new AseguradoraDTO();
        dto.setIdAseguradora(e.getIdAseguradora());
        dto.setNombre(e.getNombre());
        dto.setResponsable(e.getResponsable());
        dto.setTelefono(e.getTelefono());
        return dto;
    }
}
