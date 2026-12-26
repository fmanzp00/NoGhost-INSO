package es.unileon.noghost.negocio;

import es.unileon.noghost.comunes.FranjaHoraria;
import java.time.LocalTime;

/**
 * Descanso dentro de un {@link Turno} de trabajo en el que el empleado no atiende citas (DCD Fig. 6).
 */
public record Pausa(LocalTime horaInicio, LocalTime horaFin) {

    public Pausa {
        if (horaInicio == null || horaFin == null) {
            throw new IllegalArgumentException("Las horas de inicio y fin de la pausa son obligatorias.");
        }
        if (!horaFin.isAfter(horaInicio)) {
            throw new IllegalArgumentException("El fin de la pausa debe ser posterior al inicio.");
        }
    }

    /** Indica si el intervalo horario de la franja invade esta pausa. */
    public boolean seSolapaCon(FranjaHoraria franja) {
        if (franja == null) {
            throw new IllegalArgumentException("La franja a comprobar no puede ser nula.");
        }
        return franja.horaInicio().isBefore(horaFin) && horaInicio.isBefore(franja.horaFin());
    }
}
