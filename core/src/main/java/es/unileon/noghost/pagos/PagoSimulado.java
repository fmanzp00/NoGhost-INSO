package es.unileon.noghost.pagos;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/** Pasarela de PAYMENT_MODE=mock: simula los cargos sin llamadas externas. */
public class PagoSimulado implements PasarelaPago {

    private final Clock reloj;
    private boolean aceptarCargos;
    private long contador;

    public PagoSimulado(Clock reloj) {
        this(reloj, true);
    }

    public PagoSimulado(Clock reloj, boolean aceptarCargos) {
        if (reloj == null) {
            throw new IllegalArgumentException("Falta el reloj.");
        }
        this.reloj = reloj;
        this.aceptarCargos = aceptarCargos;
    }

    public boolean isAceptarCargos() {
        return aceptarCargos;
    }

    public void setAceptarCargos(boolean aceptarCargos) {
        this.aceptarCargos = aceptarCargos;
    }

    @Override
    public CargoTarjeta cobrar(MetodoPago m, BigDecimal importe) {
        if (importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("El importe del cargo debe ser mayor que cero.");
        }
        boolean aceptado = aceptarCargos && m != null && m.isValido();
        return new CargoTarjeta(0, importe, LocalDateTime.now(reloj), m, "SIM-" + ++contador, aceptado);
    }

    @Override
    public boolean devolver(CargoTarjeta c, BigDecimal importe) {
        if (c == null || importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("Indica el cargo y un importe mayor que cero.");
        }
        return aceptarCargos && c.isAceptado() && importe.compareTo(c.getImporte()) <= 0;
    }
}
