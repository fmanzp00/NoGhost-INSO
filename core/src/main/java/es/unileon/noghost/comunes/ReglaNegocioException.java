package es.unileon.noghost.comunes;

/**
 * Se incumple una regla del negocio: por ejemplo, cancelar una cita ya cancelada o reservar
 * fuera del horario del local.
 *
 * <p>El mensaje va escrito para el usuario: el manejador global de errores lo muestra tal cual.
 */
public class ReglaNegocioException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }

    public ReglaNegocioException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
