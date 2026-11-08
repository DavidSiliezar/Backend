package Api.Cocesna.Marca.Repository;

import Api.Cocesna.Marca.Entity.MarcaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MarcaRepository extends JpaRepository<MarcaEntity, Integer> {
    List<MarcaEntity> findByNombremarca(String nombremarca);
}
