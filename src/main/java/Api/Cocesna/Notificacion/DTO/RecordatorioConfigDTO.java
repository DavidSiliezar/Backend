package Api.Cocesna.Notificacion.DTO;

import lombok.Data;

import java.util.List;

/** Ajustes de recordatorios que edita el administrador / técnico desde la pantalla de Mantenimiento. */
@Data
public class RecordatorioConfigDTO {

    /**
     * Recordatorios predeterminados de un mantenimiento programado: TRIMESTRE (90 días antes), SEMANA (7 días antes),
     * DIA (24 h antes) y HORA (1 h antes), más SEMESTRE (180 días), CUATRIMESTRE (120 días, cada 4 meses) y MES (30 días) opcionales. "TODAS" equivale a las siete; lista vacía = ninguno.
     */
    private List<String> mantenimientoAvisos;
}
