package es.unileon.noghost.reservas;

/**
 * Patrón Chain of Responsibility: eslabón base de la cadena de validación de una reserva
 * (DCD Figs. 9 y 29).
 *
 * <p>Cada validador comprueba una única regla de negocio sobre {@link ReservaBuilder}; si se
 * incumple lanza {@link es.unileon.noghost.comunes.ReglaNegocioException} y corta la cadena.
 */
public abstract class ValidadorReserva {

    private ValidadorReserva siguiente;

    /** Enlaza el siguiente eslabón y lo devuelve para encadenar de forma fluida. */
    public final ValidadorReserva enlazar(ValidadorReserva siguiente) {
        this.siguiente = siguiente;
        return siguiente;
    }

    /** Ejecuta esta comprobación y, si pasa, delega en el siguiente validador de la cadena. */
    public final void validar(ReservaBuilder reserva) {
        if (reserva == null) {
            throw new IllegalArgumentException("La reserva a validar no puede ser nula.");
        }
        comprobar(reserva);
        if (siguiente != null) {
            siguiente.validar(reserva);
        }
    }

    protected abstract void comprobar(ReservaBuilder reserva);
}
