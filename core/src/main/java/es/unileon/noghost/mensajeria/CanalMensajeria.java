package es.unileon.noghost.mensajeria;

import es.unileon.noghost.comunes.IntegracionException;
import java.util.List;

/**
 * Contrato de mensajería externa para enviar avisos y respuestas al cliente (patrón Adapter,
 * DCD Fig. 12).
 *
 * <p>Permite que el núcleo de avisos y recordatorios envíe mensajes sin depender de la librería
 * concreta de Telegram ni de ningún otro canal externo.
 */
public interface CanalMensajeria {

    /**
     * Envía un mensaje de texto al destinatario identificado en el canal (por ejemplo, un
     * {@code chatId} de Telegram).
     *
     * @throws IntegracionException si falla la comunicación con el canal externo
     */
    void enviar(String destinatario, String texto);

    /**
     * Envía un mensaje acompañado de opciones rápidas de selección (por ejemplo, teclado de
     * botones en Telegram). Por defecto delega en {@link #enviar(String, String)}.
     *
     * @throws IntegracionException si falla la comunicación con el canal externo
     */
    default void enviarConOpciones(String destinatario, String texto, List<String> opciones) {
        enviar(destinatario, texto);
    }

    /** Indica si el canal está configurado y listo para entregar mensajes. */
    default boolean estaDisponible() {
        return true;
    }
}
