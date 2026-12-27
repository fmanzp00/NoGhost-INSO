package es.unileon.noghost.pagos;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Cobro hecho en el mostrador (DCD Fig. 14). */
public class CobroPresencial extends Pago {

    private final String medio;
    private final BigDecimal importeRecibido;

    public CobroPresencial(long id, BigDecimal importe, LocalDateTime fechaHora, String medio,
            BigDecimal importeRecibido) {
        super(id, importe, fechaHora);
        if (medio == null || medio.isBlank()) {
            throw new IllegalArgumentException("Indica el medio de pago.");
        }
        if (importeRecibido == null || importeRecibido.compareTo(importe) < 0) {
            throw new IllegalArgumentException("El importe recibido no cubre el total.");
        }
        this.medio = medio;
        this.importeRecibido = importeRecibido;
    }

    public String getMedio() {
        return medio;
    }

    public BigDecimal getImporteRecibido() {
        return importeRecibido;
    }

    public BigDecimal getCambio() {
        return importeRecibido.subtract(getImporte());
    }

    @Override
    public BigDecimal aportacionACaja() {
        return getImporte();
    }
}
