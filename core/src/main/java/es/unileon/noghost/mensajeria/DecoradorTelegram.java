package es.unileon.noghost.mensajeria;

import es.unileon.noghost.comunes.IntegracionException;
import es.unileon.noghost.comunes.PersistenciaException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Añade Telegram al aviso (patrón Decorator, RF-22): lo manda al chat vinculado del cliente y
 * después lo pasa al notificador envuelto, que acaba guardándolo en el panel.
 *
 * <p>Si Telegram falla, no está configurado o no se puede dejar el mensaje en la cola de salida,
 * el aviso no se pierde: se queda en el panel sin la marca de enviado por Telegram, y el fallo
 * solo se apunta en el log.
 */
public class DecoradorTelegram extends DecoradorNotificador {

    private static final Logger LOG = Logger.getLogger(DecoradorTelegram.class.getName());

    private final CanalMensajeria canal;
    private final String chatId;

    public DecoradorTelegram(Notificador envuelto, CanalMensajeria canal, String chatId) {
        super(envuelto);
        this.canal = Objects.requireNonNull(canal, "canal");
        Objects.requireNonNull(chatId, "chatId");
        if (chatId.isBlank()) {
            throw new IllegalArgumentException("Hace falta el chat de Telegram del cliente");
        }
        this.chatId = chatId;
    }

    @Override
    public void enviar(Notificacion n) {
        if (canal.estaDisponible()) {
            try {
                canal.enviar(chatId, n.componerTexto());
                n.marcarEnviadaPorTelegram();
            } catch (IntegracionException | PersistenciaException e) {
                LOG.log(Level.WARNING, "No se pudo mandar el aviso por Telegram al cliente "
                        + n.getDestinatario().getId() + "; queda solo en su panel", e);
            }
        } else {
            LOG.warning(() -> "Telegram no está configurado: el aviso al cliente "
                    + n.getDestinatario().getId() + " queda solo en su panel");
        }
        super.enviar(n);
    }
}
