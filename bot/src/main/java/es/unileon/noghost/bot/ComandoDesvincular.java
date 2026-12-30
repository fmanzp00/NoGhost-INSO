package es.unileon.noghost.bot;

import es.unileon.noghost.control.ControladorTelegram;
import java.util.Objects;

/**
 * Orden {@code /desvincular} del bot (RF-18, CU-18): desasocia el chat de la cuenta del cliente.
 */
public class ComandoDesvincular implements Comando {

    private final ControladorTelegram controlador;
    private final Runnable alDesvincular;

    public ComandoDesvincular(ControladorTelegram controlador) {
        this(controlador, null);
    }

    public ComandoDesvincular(ControladorTelegram controlador, Runnable alDesvincular) {
        this.controlador = Objects.requireNonNull(controlador, "controlador");
        this.alDesvincular = alDesvincular;
    }

    @Override
    public String ejecutar(MensajeEntrada mensaje) {
        controlador.desvincular(mensaje.chatId());
        if (alDesvincular != null) {
            alDesvincular.run();
        }
        return "Tu cuenta de Telegram ha quedado desvinculada. Usa /login si quieres volver a conectarla.";
    }
}
