package es.unileon.noghost.bot;

/**
 * Orden ejecutable por el bot de Telegram (patrón Command).
 *
 * <p>Cada orden concreta encapsula una acción del chat ({@code /login}, {@code /reservar},
 * {@code /cancelar}, {@code /desvincular}...) y devuelve el texto de respuesta al usuario.
 */
@FunctionalInterface
public interface Comando {

    /** Ejecuta la orden para el mensaje recibido y devuelve la respuesta para el usuario. */
    String ejecutar(MensajeEntrada mensaje);
}
