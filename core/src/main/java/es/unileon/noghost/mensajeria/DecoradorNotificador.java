package es.unileon.noghost.mensajeria;

import java.util.Objects;

/**
 * Decorador base (patrón Decorator): es un {@link Notificador} que envuelve a otro y le pasa el
 * aviso. Cada subclase añade su canal antes o después de llamar a {@code super.enviar}.
 *
 * <p>Como un decorador siempre necesita algo que envolver, y al final de la cadena siempre está
 * {@link NotificadorPanel}, no se puede montar un aviso que vaya solo a Telegram.
 */
public abstract class DecoradorNotificador implements Notificador {

    protected final Notificador envuelto;

    protected DecoradorNotificador(Notificador envuelto) {
        this.envuelto = Objects.requireNonNull(envuelto, "envuelto");
    }

    @Override
    public void enviar(Notificacion n) {
        envuelto.enviar(n);
    }
}
