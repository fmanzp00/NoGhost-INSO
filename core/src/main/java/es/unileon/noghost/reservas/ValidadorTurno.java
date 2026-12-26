package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.usuarios.Empleado;

/**
 * Eslabón de la cadena que verifica que la franja elegida cae dentro del turno laboral del
 * profesional y no coincide con pausas ni ausencias (RF-16, DCD Fig. 29).
 */
public class ValidadorTurno extends ValidadorReserva {

    private final GestorDisponibilidad disponibilidad;

    public ValidadorTurno(GestorDisponibilidad disponibilidad) {
        if (disponibilidad == null) {
            throw new IllegalArgumentException("El gestor de disponibilidad es obligatorio.");
        }
        this.disponibilidad = disponibilidad;
    }

    @Override
    protected void comprobar(ReservaBuilder reserva) {
        Empleado profesional = reserva.getProfesional();
        FranjaHoraria franja = reserva.getFranja();
        if (profesional == null || franja == null) {
            throw new ReglaNegocioException("Debes elegir un profesional y una franja horaria.");
        }
        if (!disponibilidad.estaEnTurno(profesional, franja)) {
            throw new ReglaNegocioException(
                    "El profesional seleccionado no tiene turno disponible en esa franja horaria.");
        }
    }
}
