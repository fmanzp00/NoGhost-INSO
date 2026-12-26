package es.unileon.noghost.antighosting;

import java.math.BigDecimal;

/**
 * Penalización por una cita (DCD Fig. 11).
 * Stub de contrato (PT2.F): solo lo que usan ServicioCobros y ControladorCitas.
 * Lo completa Erik en PT2.E; al llegar su versión, se queda la suya.
 * Usa idCita e idCliente hasta que existan Cita y Cliente en main.
 */
public final class Penalizacion {

    private enum Estado { PENDIENTE, CARGADA, PAGADA }

    private final long id;
    private final long idCita;
    private final long idCliente;
    private final BigDecimal importe;
    private Estado estado = Estado.PENDIENTE;

    public Penalizacion(long id, long idCita, long idCliente, BigDecimal importe) {
        if (importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("El importe de la penalización debe ser mayor que cero.");
        }
        this.id = id;
        this.idCita = idCita;
        this.idCliente = idCliente;
        this.importe = importe;
    }

    public long getId() {
        return id;
    }

    public long getIdCita() {
        return idCita;
    }

    public long getIdCliente() {
        return idCliente;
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
