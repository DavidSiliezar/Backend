package Api.Cocesna.Usuario.Repository;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<UsuarioEntity, Integer> {
    
    @EntityGraph(attributePaths = {"rol"})
    Page<UsuarioEntity> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"rol"})
    Optional<UsuarioEntity> findById(Integer id);

    @EntityGraph(attributePaths = {"rol"})
    List<UsuarioEntity> findByNombre(String nombre);

    @EntityGraph(attributePaths = {"rol"})
    Optional<UsuarioEntity> findByCorreo(String correo);

    @EntityGraph(attributePaths = {"rol"})
    Optional<UsuarioEntity> findByCorreoIgnoreCase(String correo);

    boolean existsByCorreo(String correo);

    @EntityGraph(attributePaths = {"rol"})
    List<UsuarioEntity> findByRol_NombrerolIn(java.util.Collection<String> nombresRol);

    /** Cuenta existente y no dada de baja (ACTIVO = 1). */
    boolean existsByCorreoAndActivo(String correo, Integer activo);

    long countByRol_NombrerolIgnoreCaseAndActivo(String nombrerol, Integer activo);

    /** Administradores activos sin lista de interfaces guardada = acceso total. */
    long countByRol_NombrerolIgnoreCaseAndActivoAndInterfacesIsNull(String nombrerol, Integer activo);
}
