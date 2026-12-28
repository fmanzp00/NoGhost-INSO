package es.unileon.noghost.comunes;

/**
 * Fallo de un servicio externo (Telegram, correo SMTP o pasarela de pago): no responde,
 * rechaza la petición o tarda más de lo permitido. Envuelve la excepción original como causa.
 *
 * <p>El mensaje es técnico y va al log; al usuario se le muestra un aviso genérico.
 */
public class IntegracionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public IntegracionException(String mensaje) {
        super(mensaje);
    }

    public IntegracionException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
