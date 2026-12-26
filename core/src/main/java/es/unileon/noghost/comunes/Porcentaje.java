package es.unileon.noghost.comunes;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Porcentaje entre 0 y 100 aplicable sobre un importe {@link Dinero} (DCD Fig. 2).
 */
public record Porcentaje(BigDecimal valor) implements Comparable<Porcentaje> {

    private static final BigDecimal CIEN_DECIMAL = BigDecimal.valueOf(100);

    public static final Porcentaje CERO = new Porcentaje(BigDecimal.ZERO);
    public static final Porcentaje CIEN = new Porcentaje(CIEN_DECIMAL);

    public Porcentaje {
        if (valor == null) {
            throw new IllegalArgumentException("El valor del porcentaje no puede ser nulo.");
        }
        if (valor.signum() < 0 || valor.compareTo(CIEN_DECIMAL) > 0) {
            throw new IllegalArgumentException(
                    "El porcentaje debe estar entre 0 y 100: " + valor.toPlainString() + ".");
        }
        valor = valor.stripTrailingZeros();
    }

    public static Porcentaje de(int valor) {
        return new Porcentaje(BigDecimal.valueOf(valor));
    }

    public static Porcentaje de(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El porcentaje en texto es obligatorio.");
        }
        try {
            return new Porcentaje(new BigDecimal(valor.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Porcentaje no válido: " + valor, e);
        }
    }

    /** Calcula este porcentaje sobre el importe base, redondeando al céntimo (HALF_UP). */
    public Dinero de(Dinero base) {
        if (base == null) {
            throw new IllegalArgumentException("El importe base no puede ser nulo.");
        }
        BigDecimal importe = base.cantidad()
                .multiply(valor)
                .divide(CIEN_DECIMAL, 2, RoundingMode.HALF_UP);
        return new Dinero(importe, base.moneda());
    }

    @Override
    public int compareTo(Porcentaje otro) {
        if (otro == null) {
            throw new IllegalArgumentException("El porcentaje con el que comparar no puede ser nulo.");
        }
        return valor.compareTo(otro.valor);
    }

    @Override
    public String toString() {
        return valor.toPlainString().replace('.', ',') + " %";
    }
}
