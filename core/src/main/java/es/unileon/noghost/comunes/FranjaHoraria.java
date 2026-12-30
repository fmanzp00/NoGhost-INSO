package es.unileon.noghost.comunes;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Intervalo horario semiabierto {@code [inicio, fin)} dentro de un mismo día natural (DCD Fig. 2).
 */
public record FranjaHoraria(LocalDateTime inicio, LocalDateTime fin) implements Comparable<FranjaHoraria> {

    public FranjaHoraria {
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("El inicio y el fin de la franja son obligatorios.");
        }
        if (!fin.isAfter(inicio)) {
            throw new IllegalArgumentException("El fin de la franja debe ser posterior al inicio.");
        }
        if (!inicio.toLocalDate().equals(fin.toLocalDate())) {
            throw new IllegalArgumentException("La franja horaria debe empezar y terminar el mismo día.");
        }
    }

    public static FranjaHoraria de(LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        if (fecha == null || horaInicio == null || horaFin == null) {
            throw new IllegalArgumentException("La fecha y las horas de la franja son obligatorias.");
        }
        return new FranjaHoraria(LocalDateTime.of(fecha, horaInicio), LocalDateTime.of(fecha, horaFin));
    }

    public static FranjaHoraria desdeDuracion(LocalDateTime inicio, int duracionMinutos) {
        if (inicio == null) {
            throw new IllegalArgumentException("El inicio de la franja es obligatorio.");
        }
        if (duracionMinutos <= 0) {
            throw new IllegalArgumentException("La duración de la franja debe ser mayor que 0 minutos.");
        }
        return new FranjaHoraria(inicio, inicio.plusMinutes(duracionMinutos));
    }

    public LocalDate fecha() {
        return inicio.toLocalDate();
    }

    public LocalTime horaInicio() {
        return inicio.toLocalTime();
    }

    public LocalTime horaFin() {
        return fin.toLocalTime();
    }

    public int duracionMinutos() {
        return (int) Duration.between(inicio, fin).toMinutes();
    }

    /**
     * Comprueba si este intervalo {@code [inicio, fin)} se solapa con otro.
     * Dos franjas contiguas (el fin de una coincide con el inicio de la siguiente) no se solapan.
     */
    public boolean seSolapaCon(FranjaHoraria otra) {
        if (otra == null) {
            throw new IllegalArgumentException("La franja con la que comparar no puede ser nula.");
        }
        return this.inicio.isBefore(otra.fin) && otra.inicio.isBefore(this.fin);
    }

    /**
     * Horas enteras completas desde {@code instante} hasta el inicio de esta franja.
     * Si faltan 23 h y 59 min devuelve 23; si la franja ya ha empezado devuelve un valor negativo.
     */
    public long horasDesde(LocalDateTime instante) {
        if (instante == null) {
            throw new IllegalArgumentException("El instante de referencia no puede ser nulo.");
        }
        long segundos = Duration.between(instante, inicio).toSeconds();
        return Math.floorDiv(segundos, 3600L);
    }

    /** Copia esta franja conservando sus horas de inicio y fin en otra fecha. */
    public FranjaHoraria enFecha(LocalDate nuevaFecha) {
        if (nuevaFecha == null) {
            throw new IllegalArgumentException("La nueva fecha no puede ser nula.");
        }
        return de(nuevaFecha, inicio.toLocalTime(), fin.toLocalTime());
    }

    @Override
    public int compareTo(FranjaHoraria otra) {
        if (otra == null) {
            throw new IllegalArgumentException("La franja con la que ordenar no puede ser nula.");
        }
        int comparacionInicio = inicio.compareTo(otra.inicio);
        return comparacionInicio != 0 ? comparacionInicio : fin.compareTo(otra.fin);
    }
}
