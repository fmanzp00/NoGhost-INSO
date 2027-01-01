package es.unileon.noghost.control;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Vistas de la agenda (RF-33) y cálculo del periodo que abarca cada una. */
public enum ModoAgenda {

    /** Un solo día. */
    DIA,
    /** Semana de lunes a domingo. */
    SEMANA;

    /** Primer día del periodo que contiene la fecha. */
    public LocalDate desde(LocalDate fecha) {
        return this == DIA ? fecha : fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** Último día del periodo que contiene la fecha. */
    public LocalDate hasta(LocalDate fecha) {
        return this == DIA ? fecha : fecha.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }

    /**
     * La misma fecha un periodo antes o después.
     *
     * @param sentido {@code 1} para avanzar y {@code -1} para retroceder
     */
    public LocalDate desplazar(LocalDate fecha, int sentido) {
        return this == DIA ? fecha.plusDays(sentido) : fecha.plusWeeks(sentido);
    }
}
