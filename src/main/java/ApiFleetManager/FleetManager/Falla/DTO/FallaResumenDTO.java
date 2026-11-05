package ApiFleetManager.FleetManager.Falla.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Conteos para los indicadores de la pantalla de fallas. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FallaResumenDTO {
    private long total;
    private long pendientes;
    private long enRevision;
    private long resueltas;
    private long descartadas;
    /** Fallas abiertas (pendientes o en revision) con gravedad ALTA o CRITICA. */
    private long criticasAbiertas;
}
