package Api.Cocesna.Usuario.Service;

import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.InicialesAeronauticas;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Al arrancar, cambia los carnets viejos (inventados, con numeros) por las iniciales en alfabeto aeronautico.
 * Solo toca valores con numeros: las iniciales escritas por el administrador (solo letras) no se tocan, asi que
 * correrlo en cada arranque no cambia nada despues de la primera vez. Un usuario que falle no detiene a los demas.
 */
@Component
public class MigracionIniciales implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigracionIniciales.class);

    private final UsuarioRepository repo;

    public MigracionIniciales(UsuarioRepository repo) {
        this.repo = repo;
    }

    @Override
    public void run(ApplicationArguments args) {
        int cambiados = 0;
        int fallidos = 0;
        for (UsuarioEntity u : repo.findAll()) {
            if (!InicialesAeronauticas.esCarnetViejo(u.getCarnet())) continue;
            try {
                u.setCarnet(InicialesAeronauticas.generar(u.getNombre(), u.getApellido()));
                repo.saveAndFlush(u);
                cambiados++;
            } catch (RuntimeException e) {
                fallidos++;
                log.warn("No se pudieron poner las iniciales del usuario {}: {}", u.getIdUsuario(), e.getMessage());
            }
        }
        if (cambiados + fallidos > 0) {
            log.info("Iniciales aeronauticas: {} usuarios actualizados, {} pendientes", cambiados, fallidos);
        }
    }
}
