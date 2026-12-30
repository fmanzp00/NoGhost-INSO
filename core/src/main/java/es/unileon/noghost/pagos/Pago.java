package es.unileon.noghost.pagos;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Pago registrado en el local (DCD Fig. 14). */
public abstract class Pago {

    private final long id;
    private final BigDecimal importe;
    private final LocalDateTime fechaHora;

    protected Pago(long id, BigDecimal importe, LocalDateTime fechaHora) {
        if (importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("El importe debe ser mayor que cero.");
        }
        if (fechaHora == null) {
            throw new IllegalArgumentException("Falta la fecha y hora del pago.");
        }
        this.id = id;
        this.importe = importe;
        this.fechaHora = fechaHora;
    }

    public long getId() {
        return id;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    /** Cantidad que este pago aporta a la caja de efectivo. */
    public abstract BigDecimal aportacionACaja();
}
