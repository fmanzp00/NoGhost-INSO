package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Eslabón de la cadena de validación (Chain of Responsibility) que exige una antelación mínima
 * para modificar una cita y prohíbe moverla a una franja pasada (RF-35, DCD Fig. 29).
 */
public class ValidadorAntelacion extends ValidadorReserva {

    /** Antelación mínima por defecto para modificar una cita (24 horas). */
    public static final long HORAS_MINIMAS = 24L;

    private final Clock reloj;
    private final FranjaHoraria franjaOriginal;
    private final long horasMinimas;

    public ValidadorAntelacion(Clock reloj, FranjaHoraria franjaOriginal) {
        this(reloj, franjaOriginal, HORAS_MINIMAS);
    }

    public ValidadorAntelacion(Clock reloj, FranjaHoraria franjaOriginal, long horasMinimas) {
        if (reloj == null) {
            throw new IllegalArgumentException("El reloj es obligatorio.");
        }
        if (franjaOriginal == null) {
            throw new IllegalArgumentException("La franja original de la cita es obligatoria.");
        }
        if (horasMinimas < 0) {
            throw new IllegalArgumentException("Las horas mínimas de antelación no pueden ser negativas.");
        }
        this.reloj = reloj;
        this.franjaOriginal = franjaOriginal;
        this.horasMinimas = horasMinimas;
    }

    @Override
    protected void comprobar(ReservaBuilder reserva) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (franjaOriginal.horasDesde(ahora) < horasMinimas) {
            throw new ReglaNegocioException(
                    "Solo se puede modificar una cita con al menos " + horasMinimas
                            + " horas de antelación.");
        }
        FranjaHoraria nuevaFranja = reserva.getFranja();
        if (nuevaFranja == null) {
            throw new ReglaNegocioException("Debes elegir una nueva fecha y hora.");
        }
        if (nuevaFranja.inicio().isBefore(ahora)) {
            throw new ReglaNegocioException(
                    "No se puede mover la cita a una fecha u hora que ya ha pasado.");
        }
    }
}
