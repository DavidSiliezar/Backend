package Api.Cocesna.Sesion.Service;

import Api.Cocesna.Security.JwtService;
import Api.Cocesna.Sesion.Entity.SesionEntity;
import Api.Cocesna.Sesion.Repository.SesionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class SesionService {

    public static final long INACTIVIDAD_MINUTOS = 45L;
    public static final String MOTIVO_CIERRE_MANUAL = "CIERRE_MANUAL";
    private static final long INACTIVIDAD_MS = INACTIVIDAD_MINUTOS * 60L * 1000L;
    private static final long VIGENCIA_EN_MEMORIA_MS = 15_000L;
    private static final int MAXIMO_EN_MEMORIA = 5000;
    private static final long CONSERVAR_CERRADAS_MS = 7L * 24L * 60L * 60L * 1000L;

    private final SesionRepository repo;
    private final ConcurrentHashMap<String, Long> vigentesHasta = new ConcurrentHashMap<>();

    public SesionService(SesionRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public String crear(Integer idUsuario, String plataforma, String ip, String agente) {
        Date ahora = new Date();
        SesionEntity sesion = new SesionEntity();
        sesion.setIdSesion(UUID.randomUUID().toString());
        sesion.setIdUsuario(idUsuario);
        sesion.setFechaInicio(ahora);
        sesion.setFechaUltimaActividad(ahora);
        sesion.setFechaExpira(new Date(ahora.getTime() + JwtService.SESION_MILISEGUNDOS));
        sesion.setActiva(1);
        sesion.setPlataforma(recortar(plataforma, 20));
        sesion.setIp(recortar(ip, 60));
        sesion.setAgente(recortar(agente, 250));
        repo.save(sesion);
        return sesion.getIdSesion();
    }

    @Transactional
    public boolean estaVigente(String idSesion) {
        if (idSesion == null || idSesion.isBlank()) {
            return false;
        }
        long ahora = System.currentTimeMillis();
        Long hasta = vigentesHasta.get(idSesion);
        if (hasta != null && hasta > ahora) {
            return true;
        }
        vigentesHasta.remove(idSesion);

        Optional<SesionEntity> encontrada = repo.findById(idSesion);
        if (encontrada.isEmpty() || encontrada.get().getActiva() == null || encontrada.get().getActiva() != 1) {
            return false;
        }
        SesionEntity sesion = encontrada.get();
        if (sesion.getFechaExpira().getTime() <= ahora) {
            cerrar(idSesion, "EXPIRADA");
            return false;
        }
        if (ahora - sesion.getFechaUltimaActividad().getTime() > INACTIVIDAD_MS) {
            cerrar(idSesion, "INACTIVIDAD");
            return false;
        }
        if (vigentesHasta.size() >= MAXIMO_EN_MEMORIA) {
            vigentesHasta.clear();
        }
        vigentesHasta.put(idSesion, ahora + VIGENCIA_EN_MEMORIA_MS);
        return true;
    }

    @Transactional
    public void registrarActividad(String idSesion) {
        if (idSesion == null || idSesion.isBlank()) {
            return;
        }
        repo.actualizarActividad(idSesion, new Date());
    }

    @Transactional
    public void cerrar(String idSesion, String motivo) {
        if (idSesion == null || idSesion.isBlank()) {
            return;
        }
        vigentesHasta.remove(idSesion);
        repo.cerrar(idSesion, new Date(), motivo);
    }

    @Scheduled(cron = "0 15 3 * * *", zone = "America/El_Salvador")
    @Transactional
    public void depurar() {
        long ahora = System.currentTimeMillis();
        Date ahoraFecha = new Date(ahora);
        int inactivas = repo.cerrarInactivas(ahoraFecha, new Date(ahora - INACTIVIDAD_MS));
        int expiradas = repo.cerrarExpiradas(ahoraFecha);
        int eliminadas = repo.eliminarCerradasAntesDe(new Date(ahora - CONSERVAR_CERRADAS_MS));
        vigentesHasta.clear();
        log.info("Sesiones depuradas: {} por inactividad, {} expiradas, {} eliminadas", inactivas, expiradas, eliminadas);
    }

    private static String recortar(String texto, int maximo) {
        if (texto == null) return null;
        String limpio = texto.trim();
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo);
    }
}
