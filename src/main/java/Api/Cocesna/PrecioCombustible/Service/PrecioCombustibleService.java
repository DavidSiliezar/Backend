package Api.Cocesna.PrecioCombustible.Service;

import Api.Cocesna.PrecioCombustible.DTO.PrecioCombustibleDTO;
import Api.Cocesna.PrecioCombustible.Entity.PrecioCombustibleEntity;
import Api.Cocesna.PrecioCombustible.Repository.PrecioCombustibleRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Precio del galon por tipo de combustible; lo fija la gestion desde la web y lo usa la app al registrar cargas. */
@Service
@Transactional(readOnly = true)
public class PrecioCombustibleService {

    public static final List<String> TIPOS = List.of("Gasolina Regular", "Gasolina Súper", "Diésel");
    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("99.999");

    private final PrecioCombustibleRepository repo;
    private final UsuarioRepository usuarioRepo;

    public PrecioCombustibleService(PrecioCombustibleRepository repo, UsuarioRepository usuarioRepo) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
    }

    /** Los tres tipos, siempre en el mismo orden; precio null si nadie lo ha fijado. */
    public List<PrecioCombustibleDTO> listar() {
        Map<String, PrecioCombustibleEntity> filas = repo.findAll().stream()
                .collect(Collectors.toMap(PrecioCombustibleEntity::getTipoCombustible, Function.identity(), (a, b) -> a));
        List<PrecioCombustibleDTO> lista = new ArrayList<>();
        for (String tipo : TIPOS) lista.add(aDTO(tipo, filas.get(tipo)));
        return lista;
    }

    @Transactional
    public PrecioCombustibleDTO actualizar(String tipoRaw, BigDecimal precio, String correo) {
        String tipo = normalizarTipo(tipoRaw);
        if (precio == null || precio.signum() <= 0) throw new IllegalArgumentException("El precio debe ser mayor a 0");
        if (precio.compareTo(PRECIO_MAXIMO) > 0) throw new IllegalArgumentException("El precio no puede superar 99.999");
        if (precio.stripTrailingZeros().scale() > 3) throw new IllegalArgumentException("El precio admite como máximo 3 decimales");

        PrecioCombustibleEntity fila = repo.findById(tipo).orElseGet(() -> {
            PrecioCombustibleEntity nueva = new PrecioCombustibleEntity();
            nueva.setTipoCombustible(tipo);
            return nueva;
        });
        fila.setPrecio(precio.setScale(3, RoundingMode.HALF_UP));
        fila.setFechaActualizacion(new Date());
        fila.setUsuarioActualizo(correo == null ? null : usuarioRepo.findByCorreoIgnoreCase(correo).orElse(null));
        return aDTO(tipo, repo.save(fila));
    }

    public BigDecimal precioParaVehiculo(String tipoCombustibleVehiculo) {
        String t = tipoCombustibleVehiculo == null ? "" : tipoCombustibleVehiculo.trim().toLowerCase().replace("é", "e");
        List<String> candidatos = t.contains("diesel")
                ? List.of("Diésel")
                : List.of("Gasolina Regular", "Gasolina Súper");
        for (String tipo : candidatos) {
            BigDecimal precio = repo.findById(tipo).map(PrecioCombustibleEntity::getPrecio).orElse(null);
            if (precio != null && precio.signum() > 0) return precio;
        }
        throw new IllegalArgumentException("El precio del galón de " + candidatos.get(0)
                + " aún no está configurado en el sistema web. Solicítalo al administrador.");
    }

    /** Acepta variantes sin tilde ("Diesel", "Super", "regular"). */
    public static String normalizarTipo(String tipo) {
        String t = tipo == null ? "" : tipo.trim().toLowerCase().replace("é", "e").replace("ú", "u");
        if (t.contains("diesel")) return "Diésel";
        if (t.contains("super")) return "Gasolina Súper";
        if (t.contains("regular")) return "Gasolina Regular";
        throw new IllegalArgumentException("Tipo de combustible inválido. Use 'Gasolina Regular', 'Gasolina Súper' o 'Diésel'");
    }

    private static PrecioCombustibleDTO aDTO(String tipo, PrecioCombustibleEntity e) {
        PrecioCombustibleDTO dto = new PrecioCombustibleDTO();
        dto.setTipoCombustible(tipo);
        if (e != null) {
            dto.setPrecio(e.getPrecio());
            dto.setFechaActualizacion(e.getFechaActualizacion());
            UsuarioEntity u = e.getUsuarioActualizo();
            if (u != null) {
                dto.setActualizadoPor(((u.getNombre() == null ? "" : u.getNombre()) + " "
                        + (u.getApellido() == null ? "" : u.getApellido())).trim());
            }
        }
        return dto;
    }
}
