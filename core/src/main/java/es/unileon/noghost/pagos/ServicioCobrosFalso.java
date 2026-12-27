package es.unileon.noghost.pagos;

import es.unileon.noghost.antighosting.Penalizacion;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Doble en memoria de ServicioCobros para pruebas: nunca cobra con tarjeta. */
public class ServicioCobrosFalso implements ServicioCobros {

    private final Clock reloj;
    private final List<Penalizacion> penalizaciones = new ArrayList<>();
    private final Map<Long, BigDecimal> preciosDeCitas = new HashMap<>();

    public ServicioCobrosFalso(Clock reloj) {
        if (reloj == null) {
            throw new IllegalArgumentException("Falta el reloj.");
        }
        this.reloj = reloj;
    }

    /** Da de alta una cita con su precio para poder cobrarla. */
    public void anadirCita(long idCita, BigDecimal precio) {
        if (precio == null || precio.signum() < 0) {
            throw new IllegalArgumentException("El precio de la cita no puede ser negativo.");
        }
        preciosDeCitas.put(idCita, precio);
    }

    @Override
    public void cobrarPenalizacion(Penalizacion p) {
        if (p == null) {
            throw new IllegalArgumentException("Falta la penalización.");
        }
        p.marcarPendiente();
        if (!penalizaciones.contains(p)) {
            penalizaciones.add(p);
        }
    }

    @Override
    public CobroPresencial registrarCobroPresencial(long idCliente, long idCita, BigDecimal recibido,
            long idEmpleado) {
        if (recibido == null) {
            throw new IllegalArgumentException("Falta el importe recibido.");
        }
        BigDecimal precio = preciosDeCitas.get(idCita);
        if (precio == null) {
            throw new IllegalArgumentException("No existe la cita " + idCita + ".");
        }
        BigDecimal total = precio.add(deudaDe(idCliente));
        if (recibido.compareTo(total) < 0) {
            throw new IllegalArgumentException("El importe recibido no cubre el total.");
        }
        CobroPresencial cobro = new CobroPresencial(0, total, LocalDateTime.now(reloj), "EFECTIVO", recibido);
        pendientesDe(idCliente).forEach(Penalizacion::marcarPagada);
        return cobro;
    }

    @Override
    public BigDecimal deudaDe(long idCliente) {
        return pendientesDe(idCliente).stream()
                .map(Penalizacion::getImporte)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Penalizaciones recibidas, para comprobarlas en los tests. */
    public List<Penalizacion> getPenalizaciones() {
        return Collections.unmodifiableList(penalizaciones);
    }

    private List<Penalizacion> pendientesDe(long idCliente) {
        return penalizaciones.stream()
                .filter(p -> !p.estaCobrada() && p.getIdCliente() == idCliente)
                .toList();
    }
}
