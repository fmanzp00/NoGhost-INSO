package es.unileon.noghost.pagos;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Intento de cargo en tarjeta, aceptado o no (DCD Fig. 14). */
public class CargoTarjeta extends Pago {

    private final MetodoPago metodo;
    private final String referencia;
    private final boolean aceptado;

    public CargoTarjeta(long id, BigDecimal importe, LocalDateTime fechaHora, MetodoPago metodo,
            String referencia, boolean aceptado) {
        super(id, importe, fechaHora);
        if (referencia == null || referencia.isBlank()) {
            throw new IllegalArgumentException("Falta la referencia del cargo.");
        }
        if (aceptado && metodo == null) {
            throw new IllegalArgumentException("Un cargo aceptado necesita un método de pago.");
        }
        this.metodo = metodo;
        this.referencia = referencia;
        this.aceptado = aceptado;
    }

    /** Puede ser null si el cargo no se aceptó. */
    public MetodoPago getMetodo() {
        return metodo;
    }

    public String getReferencia() {
        return referencia;
    }

    public boolean isAceptado() {
        return aceptado;
    }

    @Override
    public BigDecimal aportacionACaja() {
        return BigDecimal.ZERO;
    }
}
