package es.unileon.noghost.pagos;

import java.math.BigDecimal;

/**
 * Pasarela de pago, producto del Método factoría (DCD Figs. 13 y 33).
 * crearSesionRegistro y consultarToken (RF-05, Nivel 3) se añaden con PagoStripe.
 */
public interface PasarelaPago {

    CargoTarjeta cobrar(MetodoPago m, BigDecimal importe);

    boolean devolver(CargoTarjeta c, BigDecimal importe);
}
