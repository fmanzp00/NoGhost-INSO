package es.unileon.noghost.pagos;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Doble en memoria de ServicioCobros para pruebas: nunca cobra con tarjeta. */
public class ServicioCobrosFalso implements ServicioCobros {

    private final Clock reloj;
    private final List<Penalizacion> penalizaciones = new ArrayList<>();

    public ServicioCobrosFalso(Clock reloj) {
        if (reloj == null) {
            throw new IllegalArgumentException("Falta el reloj.");
        }
        this.reloj = reloj;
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
    public CobroPresencial registrarCobroPresencial(Cliente c, Cita cita, BigDecimal recibido, Empleado e) {
        if (c == null || cita == null || recibido == null || e == null) {
            throw new IllegalArgumentException("Faltan datos para registrar el cobro.");
        }
        BigDecimal total = cita.getPrecioAplicado().add(deudaDe(c));
        if (recibido.compareTo(total) < 0) {
            throw new IllegalArgumentException("El importe recibido no cubre el total.");
        }
        CobroPresencial cobro = new CobroPresencial(0, total, LocalDateTime.now(reloj), "EFECTIVO", recibido);
        pendientesDe(c).forEach(Penalizacion::marcarPagada);
        return cobro;
    }

    @Override
    public BigDecimal deudaDe(Cliente c) {
        if (c == null) {
            throw new IllegalArgumentException("Falta el cliente.");
        }
        return pendientesDe(c).stream()
                .map(Penalizacion::getImporte)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Penalizaciones recibidas, para comprobarlas en los tests. */
    public List<Penalizacion> getPenalizaciones() {
        return Collections.unmodifiableList(penalizaciones);
    }

    private List<Penalizacion> pendientesDe(Cliente c) {
        return penalizaciones.stream()
                .filter(p -> !p.estaCobrada() && p.getCita().getCliente().getId() == c.getId())
                .toList();
    }
}
