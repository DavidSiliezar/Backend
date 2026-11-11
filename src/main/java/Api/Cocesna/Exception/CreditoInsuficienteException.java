package Api.Cocesna.Exception;

import java.math.BigDecimal;

public class CreditoInsuficienteException extends RuntimeException {

    private final BigDecimal disponible;
    private final BigDecimal monto;
    private final String periodo;

    public CreditoInsuficienteException(String mensaje, BigDecimal disponible, BigDecimal monto, String periodo) {
        super(mensaje);
        this.disponible = disponible;
        this.monto = monto;
        this.periodo = periodo;
    }

    public BigDecimal getDisponible() {
        return disponible;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public String getPeriodo() {
        return periodo;
    }
}
