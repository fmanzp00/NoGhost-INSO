package es.unileon.noghost.antighosting;

import es.unileon.noghost.reservas.Cita;
import java.math.BigDecimal;

/**
 * Penalización por una cita (DCD Fig. 11).
 * Stub de contrato (PT2.F): solo lo que usan ServicioCobros y ControladorCitas.
 * Lo completa Erik en PT2.E; al llegar su versión, se queda la suya.
 */
public final class Penalizacion {

    private enum Estado { PENDIENTE, CARGADA, PAGADA }

    private final long id;
    private final Cita cita;
    private final BigDecimal importe;
    private Estado estado = Estado.PENDIENTE;

    public Penalizacion(long id, Cita cita, BigDecimal importe) {
        if (cita == null) {
            throw new IllegalArgumentException("La penalización necesita una cita.");
        }
        if (importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("El importe de la penalización debe ser mayor que cero.");
        }
        this.id = id;
        this.cita = cita;
        this.importe = importe;
    }

    public long getId() {
        return id;
    }

    public Cita getCita() {
        return cita;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public void marcarCargada() {
        estado = Estado.CARGADA;
    }

    public void marcarPendiente() {
        estado = Estado.PENDIENTE;
    }

    public void marcarPagada() {
        estado = Estado.PAGADA;
    }

    /** Indica si ya se cobró, con tarjeta o en el local. */
    public boolean estaCobrada() {
        return estado != Estado.PENDIENTE;
    }
}
