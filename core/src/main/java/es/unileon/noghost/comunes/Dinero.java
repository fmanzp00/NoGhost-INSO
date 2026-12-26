package es.unileon.noghost.comunes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Importe monetario con moneda y precisión fija de dos decimales (DCD Fig. 2).
 */
public record Dinero(BigDecimal cantidad, String moneda) implements Comparable<Dinero> {

    public static final String MONEDA_POR_DEFECTO = "EUR";
    public static final Dinero CERO = new Dinero(BigDecimal.ZERO, MONEDA_POR_DEFECTO);

    public Dinero {
        if (cantidad == null) {
            throw new IllegalArgumentException("La cantidad de dinero no puede ser nula.");
        }
        if (moneda == null || moneda.isBlank()) {
            throw new IllegalArgumentException("La moneda es obligatoria.");
        }
        cantidad = cantidad.setScale(2, RoundingMode.HALF_UP);
        moneda = moneda.strip().toUpperCase(Locale.ROOT);
    }

    public static Dinero euros(BigDecimal cantidad) {
        return new Dinero(cantidad, MONEDA_POR_DEFECTO);
    }

    public static Dinero euros(String cantidad) {
        if (cantidad == null || cantidad.isBlank()) {
            throw new IllegalArgumentException("La cantidad en texto es obligatoria.");
        }
        try {
            return euros(new BigDecimal(cantidad.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Cantidad monetaria no válida: " + cantidad, e);
        }
    }

    public static Dinero euros(long eurosEnteros) {
        return euros(BigDecimal.valueOf(eurosEnteros));
    }

    public Dinero sumar(Dinero otro) {
        comprobarMismaMoneda(otro);
        return new Dinero(cantidad.add(otro.cantidad), moneda);
    }

    public Dinero restar(Dinero otro) {
        comprobarMismaMoneda(otro);
        return new Dinero(cantidad.subtract(otro.cantidad), moneda);
    }

    public Dinero por(Porcentaje porcentaje) {
        if (porcentaje == null) {
            throw new IllegalArgumentException("El porcentaje no puede ser nulo.");
        }
        return porcentaje.de(this);
    }

    public boolean esCero() {
        return cantidad.signum() == 0;
    }

    public boolean esPositivo() {
        return cantidad.signum() > 0;
    }

    public boolean esNegativo() {
        return cantidad.signum() < 0;
    }

    @Override
    public int compareTo(Dinero otro) {
        comprobarMismaMoneda(otro);
        return cantidad.compareTo(otro.cantidad);
    }

    @Override
    public String toString() {
        String importeTexto = cantidad.toPlainString().replace('.', ',');
        return MONEDA_POR_DEFECTO.equals(moneda) ? importeTexto + " €" : importeTexto + " " + moneda;
    }

    private void comprobarMismaMoneda(Dinero otro) {
        if (otro == null) {
            throw new IllegalArgumentException("El importe con el que operar no puede ser nulo.");
        }
        if (!moneda.equals(otro.moneda)) {
            throw new IllegalArgumentException(
                    "No se pueden mezclar monedas distintas: " + moneda + " y " + otro.moneda + ".");
        }
    }
}
