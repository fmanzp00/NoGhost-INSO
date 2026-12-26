package es.unileon.noghost.negocio;

import java.time.LocalDate;

/**
 * Periodo de fechas en el que un empleado no trabaja (vacaciones, baja, permiso) (DCD Fig. 6).
 */
public record Ausencia(LocalDate fechaInicio, LocalDate fechaFin, String motivo) {

    public Ausencia {
        if (fechaInicio == null || fechaFin == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin de la ausencia son obligatorias.");
        }
        if (fechaFin.isBefore(fechaInicio)) {
            throw new IllegalArgumentException("La fecha de fin de la ausencia no puede ser anterior a la de inicio.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("El motivo de la ausencia es obligatorio.");
        }
        motivo = motivo.strip();
    }

    /** Indica si la fecha indicada cae dentro de esta ausencia (extremos incluidos). */
    public boolean incluye(LocalDate dia) {
        if (dia == null) {
            throw new IllegalArgumentException("La fecha a comprobar no puede ser nula.");
        }
        return !dia.isBefore(fechaInicio) && !dia.isAfter(fechaFin);
    }
}
