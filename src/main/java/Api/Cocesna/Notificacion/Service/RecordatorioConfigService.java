package Api.Cocesna.Notificacion.Service;

import Api.Cocesna.Notificacion.DTO.RecordatorioConfigDTO;
import Api.Cocesna.Notificacion.Entity.ConfigRecordatorioEntity;
import Api.Cocesna.Notificacion.Repository.ConfigRecordatorioRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Lee y guarda los ajustes de los recordatorios (mantenimiento programado). */
@Service
@Transactional(readOnly = true)
public class RecordatorioConfigService {

    /** Orden canónico de los avisos de un mantenimiento, del más anticipado al más cercano. */
    public static final List<String> AVISOS_MANTENIMIENTO = List.of("SEMESTRE", "CUATRIMESTRE", "TRIMESTRE", "MES", "SEMANA", "DIA", "HORA");
    /** Los que se activan si el administrador no personalizó nada (los de siempre). */
    public static final List<String> AVISOS_PREDETERMINADOS = List.of("TRIMESTRE", "SEMANA", "DIA", "HORA");
    public static final String NINGUNO = "NINGUNO";
    public static final String TODAS = "TODAS";

    static final String K_MANT_AVISOS = "MANT_AVISOS";

    private final ConfigRecordatorioRepository repo;
    private final UsuarioRepository usuarioRepo;

    public RecordatorioConfigService(ConfigRecordatorioRepository repo, UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
    }

    // ------------------------------------------------------------------ lectura

    public RecordatorioConfigDTO obtener() {
        Map<String, String> v = new HashMap<>();
        repo.findAll().forEach(c -> v.put(c.getClave(), c.getValor()));

        RecordatorioConfigDTO dto = new RecordatorioConfigDTO();
        dto.setMantenimientoAvisos(interpretarAvisos(v.get(K_MANT_AVISOS), AVISOS_PREDETERMINADOS));
        return dto;
    }

    // ---------------------------------------------------------------- escritura

    @Transactional
    public RecordatorioConfigDTO guardar(RecordatorioConfigDTO dto, String correo) {
        if (dto == null) throw new IllegalArgumentException("Faltan los datos de los recordatorios");
        Integer idUsuario = correo == null ? null : usuarioRepo.findByCorreoIgnoreCase(correo).map(u -> u.getIdUsuario()).orElse(null);

        if (dto.getMantenimientoAvisos() != null) {
            String csv = normalizarAvisosDeMantenimiento(String.join(",", dto.getMantenimientoAvisos().isEmpty()
                    ? List.of(NINGUNO) : dto.getMantenimientoAvisos()));
            guardarValor(K_MANT_AVISOS, csv == null ? NINGUNO : csv, idUsuario);
        }
        return obtener();
    }

    private void guardarValor(String clave, String valor, Integer idUsuario) {
        ConfigRecordatorioEntity c = repo.findById(clave).orElseGet(ConfigRecordatorioEntity::new);
        c.setClave(clave);
        c.setValor(valor);
        c.setIdUsuarioActualizo(idUsuario);
        c.setFechaActualizacion(new Date());
        repo.save(c);
    }

    // ------------------------------------------------------- avisos (utilidades)

    /**
     * Valida y deja en forma canónica una lista de avisos ("semana, dia" -> "SEMANA,DIA"). "TODAS" se expande a los cuatro
     * y "NINGUNO" se conserva. Null o vacío devuelve null (= usar los predeterminados).
     */
    public static String normalizarAvisosDeMantenimiento(String crudo) {
        if (crudo == null || crudo.isBlank()) return null;
        Set<String> elegidos = new LinkedHashSet<>();
        boolean ninguno = false;
        for (String parte : crudo.split(",")) {
            String t = parte.trim().toUpperCase(Locale.ROOT);
            if (t.isEmpty()) continue;
            if (TODAS.equals(t)) elegidos.addAll(AVISOS_MANTENIMIENTO);
            else if (NINGUNO.equals(t)) ninguno = true;
            else if (AVISOS_MANTENIMIENTO.contains(t)) elegidos.add(t);
            else throw new IllegalArgumentException("Recordatorio no válido: " + parte.trim());
        }
        if (elegidos.isEmpty()) return ninguno ? NINGUNO : null;
        List<String> ordenados = new ArrayList<>();
        for (String a : AVISOS_MANTENIMIENTO) if (elegidos.contains(a)) ordenados.add(a);
        return String.join(",", ordenados);
    }

    /** Convierte el texto guardado en la lista de avisos activos. Null/vacío = {@code porDefecto}; NINGUNO = lista vacía. */
    public static List<String> interpretarAvisos(String valor, List<String> porDefecto) {
        if (valor == null || valor.isBlank()) return porDefecto;
        String n;
        try {
            n = normalizarAvisosDeMantenimiento(valor);
        } catch (IllegalArgumentException e) {
            return porDefecto;
        }
        if (n == null) return porDefecto;
        if (NINGUNO.equals(n)) return List.of();
        return List.of(n.split(","));
    }
}
