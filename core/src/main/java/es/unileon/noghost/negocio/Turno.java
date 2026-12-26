package es.unileon.noghost.negocio;

import es.unileon.noghost.comunes.FranjaHoraria;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/**
 * Horario semanal de un empleado en un día de la semana, con sus posibles {@link Pausa}s (DCD Fig. 6).
 */
public record Turno(DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFin, List<Pausa> pausas) {

    public Turno {
        if (diaSemana == null || horaInicio == null || horaFin == null) {
            throw new IllegalArgumentException("El día y las horas del turno son obligatorios.");
        }
        if (!horaFin.isAfter(horaInicio)) {
            throw new IllegalArgumentException("La hora de fin del turno debe ser posterior a la de inicio.");
        }
        pausas = (pausas == null) ? List.of() : List.copyOf(pausas);
        for (Pausa pausa : pausas) {
            if (pausa == null) {
                throw new IllegalArgumentException("El turno no admite pausas nulas.");
            }
            if (pausa.horaInicio().isBefore(horaInicio) || pausa.horaFin().isAfter(horaFin)) {
                throw new IllegalArgumentException("Toda pausa debe quedar dentro del horario del turno.");
            }
        }
    }

    public Turno(DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFin) {
        this(diaSemana, horaInicio, horaFin, List.of());
    }

    /** Comprueba si la franja cae en el día del turno, dentro de su horario y sin pisar pausas. */
    public boolean cubre(FranjaHoraria franja) {
        if (franja == null) {
            throw new IllegalArgumentException("La franja a comprobar no puede ser nula.");
        }
        if (franja.fecha().getDayOfWeek() != diaSemana) {
            return false;
        }
        if (franja.horaInicio().isBefore(horaInicio) || franja.horaFin().isAfter(horaFin)) {
            return false;
        }
        return pausas.stream().noneMatch(pausa -> pausa.seSolapaCon(franja));
    }
}
