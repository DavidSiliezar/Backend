package Api.Cocesna.Notificacion.DTO;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** Ajustes de recordatorios que edita el administrador / técnico desde la pantalla de Mantenimiento. */
@Data
public class RecordatorioConfigDTO {

    /**
     * Recordatorios predeterminados de un mantenimiento programado: TRIMESTRE (90 días antes), SEMANA (7 días antes),
     * DIA (24 h antes) y HORA (1 h antes). "TODAS" equivale a las cuatro; lista vacía = ninguno.
     */
    private List<String> mantenimientoAvisos;

    /** Si está activo, se avisa cuando el crédito de combustible de una unidad baja del mínimo. */
    private Boolean creditoMinimoActivo;

    /** Aviso cuando lo disponible es menor o igual a este monto en dólares (0 = no usar este criterio). */
    private BigDecimal creditoMinimoMonto;

    /** Aviso cuando lo disponible es menor o igual a este porcentaje del crédito del mes (0 = no usar este criterio). */
    private Integer creditoMinimoPorcentaje;
}
