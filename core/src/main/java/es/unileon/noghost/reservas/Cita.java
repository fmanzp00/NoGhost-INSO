package es.unileon.noghost.reservas;

import es.unileon.noghost.usuarios.Cliente;
import java.math.BigDecimal;

/**
 * Cita reservada (DCD Fig. 7).
 * Stub de contrato (PT2.F): solo lo que usan ServicioCobros y ControladorCitas.
 * Lo completa Erik en PT2.E; al llegar su versión, se queda la suya.
 */
public final class Cita {

    private final long id;
    private final Cliente cliente;
    private final BigDecimal precioAplicado;

    public Cita(long id, Cliente cliente, BigDecimal precioAplicado) {
        if (cliente == null) {
            throw new IllegalArgumentException("La cita necesita un cliente.");
        }
        if (precioAplicado == null || precioAplicado.signum() < 0) {
            throw new IllegalArgumentException("El precio de la cita no puede ser negativo.");
        }
        this.id = id;
        this.cliente = cliente;
        this.precioAplicado = precioAplicado;
    }

    public long getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public BigDecimal getPrecioAplicado() {
        return precioAplicado;
    }
}
