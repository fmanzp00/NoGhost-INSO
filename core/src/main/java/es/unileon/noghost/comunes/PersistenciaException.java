package es.unileon.noghost.comunes;

/**
 * Fallo de la base de datos: no se puede conectar, una consulta falla o una transacción no se
 * completa. Envuelve la {@link java.sql.SQLException} original como causa.
 *
 * <p>El mensaje es técnico y va al log; al usuario se le muestra un aviso genérico.
 */
public class PersistenciaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PersistenciaException(String mensaje) {
        super(mensaje);
    }

    public PersistenciaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
