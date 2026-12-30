package es.unileon.noghost.control;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Resumen de una cita pendiente; sustituye a Cita en el contrato hasta PT2.E/F1 de Erik. */
public record CitaPendiente(long id, long idCliente, LocalDateTime inicio, String servicio, BigDecimal precio) {

    public CitaPendiente {
        if (inicio == null) {
            throw new IllegalArgumentException("Falta la fecha y hora de la cita.");
        }
        if (servicio == null || servicio.isBlank()) {
            throw new IllegalArgumentException("El servicio de la cita no puede estar vacío.");
        }
        if (precio == null || precio.signum() < 0) {
            throw new IllegalArgumentException("El precio de la cita no puede ser negativo.");
        }
    }
}
