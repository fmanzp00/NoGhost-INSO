package es.unileon.noghost.pagos;

import es.unileon.noghost.comunes.ModoPago;
import java.time.Clock;

/** Creator del Método factoría: crea la pasarela según el modo de pago (DCD Fig. 33). */
public class FabricaPasarelas {

    private final Clock reloj;

    public FabricaPasarelas(Clock reloj) {
        if (reloj == null) {
            throw new IllegalArgumentException("Falta el reloj.");
        }
        this.reloj = reloj;
    }

    public PasarelaPago crearPasarela(ModoPago modo) {
        if (modo == null) {
            throw new IllegalArgumentException("Falta el modo de pago (PAYMENT_MODE).");
        }
        return switch (modo) {
            case OFF -> new PagoDesactivado(reloj);
            case MOCK -> new PagoSimulado(reloj);
            case REAL -> throw new UnsupportedOperationException(
                    "PAYMENT_MODE=real (Stripe Sandbox) es del Nivel 3 (RF-05) y aún no está disponible. "
                            + "Usa off o mock.");
        };
    }
}
