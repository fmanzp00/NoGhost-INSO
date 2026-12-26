package es.unileon.noghost.pagos;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/** Pasarela de PAYMENT_MODE=off: nunca cobra, el importe queda como deuda (RNF-08). */
public class PagoDesactivado implements PasarelaPago {

    private final Clock reloj;

    public PagoDesactivado(Clock reloj) {
        if (reloj == null) {
            throw new IllegalArgumentException("Falta el reloj.");
        }
        this.reloj = reloj;
    }

    @Override
    public CargoTarjeta cobrar(MetodoPago m, BigDecimal importe) {
        if (importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("El importe del cargo debe ser mayor que cero.");
        }
        return new CargoTarjeta(0, importe, LocalDateTime.now(reloj), m, "SIN-CARGO", false);
    }

    @Override
    public boolean devolver(CargoTarjeta c, BigDecimal importe) {
        if (c == null || importe == null || importe.signum() <= 0) {
            throw new IllegalArgumentException("Indica el cargo y un importe mayor que cero.");
        }
        return false;
    }
}
