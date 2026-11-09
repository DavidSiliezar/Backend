package Api.Cocesna.Notificacion.Service;

import Api.Cocesna.Notificacion.DTO.RecordatorioConfigDTO;
import Api.Cocesna.Notificacion.Entity.ConfigRecordatorioEntity;
import Api.Cocesna.Notificacion.Repository.ConfigRecordatorioRepository;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Lee y guarda los ajustes de los recordatorios (mantenimiento programado y mínimo de crédito de combustible). */
@Service
@Transactional(readOnly = true)
public class RecordatorioConfigService {

    /** Orden canónico de los avisos de un mantenimiento. */
    public static final List<String> AVISOS_MANTENIMIENTO = List.of("TRIMESTRE", "SEMANA", "DIA", "HORA");
    public static final String NINGUNO = "NINGUNO";
    public static final String TODAS = "TODAS";

    static final String K_MANT_AVISOS = "MANT_AVISOS";
    static final String K_CRED_ACTIVO = "CRED_MIN_ACTIVO";
    static final String K_CRED_MONTO = "CRED_MIN_MONTO";
    static final String K_CRED_PORCENTAJE = "CRED_MIN_PORCENTAJE";

    public static final BigDecimal MONTO_MAXIMO = new BigDecimal("99999.99");
    static final BigDecimal MONTO_POR_DEFECTO = new BigDecimal("20.00");
    static final int PORCENTAJE_POR_DEFECTO = 20;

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
        dto.setMantenimientoAvisos(interpretarAvisos(v.get(K_MANT_AVISOS), AVISOS_MANTENIMIENTO));
        dto.setCreditoMinimoActivo(!"0".equals(v.get(K_CRED_ACTIVO)));
        dto.setCreditoMinimoMonto(leerMonto(v.get(K_CRED_MONTO), MONTO_POR_DEFECTO));
        dto.setCreditoMinimoPorcentaje(leerEntero(v.get(K_CRED_PORCENTAJE), PORCENTAJE_POR_DEFECTO));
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
        if (dto.getCreditoMinimoActivo() != null) {
            guardarValor(K_CRED_ACTIVO, dto.getCreditoMinimoActivo() ? "1" : "0", idUsuario);
        }
        if (dto.getCreditoMinimoMonto() != null) {
            BigDecimal m = dto.getCreditoMinimoMonto().setScale(2, RoundingMode.HALF_UP);
            if (m.signum() < 0 || m.compareTo(MONTO_MAXIMO) > 0) {
                throw new IllegalArgumentException("El monto mínimo debe estar entre $0.00 y $99,999.99");
            }
            guardarValor(K_CRED_MONTO, m.toPlainString(), idUsuario);
        }
        if (dto.getCreditoMinimoPorcentaje() != null) {
            int p = dto.getCreditoMinimoPorcentaje();
            if (p < 0 || p > 100) throw new IllegalArgumentException("El porcentaje mínimo debe estar entre 0 y 100");
            guardarValor(K_CRED_PORCENTAJE, String.valueOf(p), idUsuario);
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

    private static BigDecimal leerMonto(String v, BigDecimal porDefecto) {
        try {
            return v == null ? porDefecto : new BigDecimal(v).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    private static int leerEntero(String v, int porDefecto) {
        try {
            return v == null ? porDefecto : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }
}
