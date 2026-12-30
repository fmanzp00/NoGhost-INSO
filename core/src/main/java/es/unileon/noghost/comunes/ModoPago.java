package es.unileon.noghost.comunes;

import java.util.Locale;

/** Modo de pago según PAYMENT_MODE (DCD Fig. 2). */
public enum ModoPago {
    OFF, MOCK, REAL;

    /** Interpreta PAYMENT_MODE; sin valor se usa OFF (RNF-08). */
    public static ModoPago desdeTexto(String valor) {
        if (valor == null || valor.isBlank()) {
            return OFF;
        }
        return switch (valor.strip().toLowerCase(Locale.ROOT)) {
            case "off" -> OFF;
            case "mock" -> MOCK;
            case "real" -> REAL;
            default -> throw new IllegalArgumentException(
                    "PAYMENT_MODE no válido: «" + valor + "». Usa off, mock o real.");
        };
    }
}
