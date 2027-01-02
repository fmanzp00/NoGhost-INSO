package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.usuarios.Empleado;

/**
 * Eslabón de la cadena que comprueba que el profesional está libre y que no se supera el aforo
 * simultáneo del establecimiento (RF-29, DCD Fig. 29).
 */
public class ValidadorAforo extends ValidadorReserva {

    private final GestorDisponibilidad disponibilidad;
    private final Long idCitaExcluida;

    public ValidadorAforo(GestorDisponibilidad disponibilidad) {
        this(disponibilidad, null);
    }

    /** Variante usada al modificar una cita para no chocar consigo misma (RF-35). */
    public ValidadorAforo(GestorDisponibilidad disponibilidad, Long idCitaExcluida) {
        if (disponibilidad == null) {
            throw new IllegalArgumentException("El gestor de disponibilidad es obligatorio.");
        }
        this.disponibilidad = disponibilidad;
        this.idCitaExcluida = idCitaExcluida;
    }

    @Override
    protected void comprobar(ReservaBuilder reserva) {
        Empleado profesional = reserva.getProfesional();
        FranjaHoraria franja = reserva.getFranja();
        if (profesional == null || franja == null) {
            throw new ReglaNegocioException("Debes elegir un profesional y una franja horaria.");
        }
        if (!disponibilidad.profesionalLibre(profesional, franja, idCitaExcluida)) {
            throw new ReglaNegocioException(
                    "El profesional seleccionado ya tiene otra cita asignada en esa franja.");
        }
        if (!disponibilidad.hayAforo(franja, idCitaExcluida)) {
            throw new ReglaNegocioException(
                    "No queda aforo disponible en el establecimiento para esa franja horaria.");
        }
    }
}
