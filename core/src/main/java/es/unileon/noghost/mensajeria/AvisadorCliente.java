package es.unileon.noghost.mensajeria;

import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.usuarios.Cliente;
import java.util.Objects;
import java.util.Optional;

/**
 * Punto de entrada de los avisos al cliente (RF-22). Decide con qué {@link Notificador} se
 * entrega cada aviso: siempre el panel y, si el cliente tiene el chat vinculado, Telegram
 * envolviéndolo (patrón Decorator). Quien avisa no sabe nada de canales.
 */
public class AvisadorCliente {

    /** Dice cuál es el chat de Telegram vinculado de un cliente, si lo tiene (RF-18). */
    @FunctionalInterface
    public interface BuscadorChat {
        Optional<String> chatDe(Cliente cliente);
    }

    /** Mientras no exista la vinculación con Telegram (RF-18), nadie tiene chat. */
    public static final BuscadorChat SIN_CHATS = cliente -> Optional.empty();

    private final NotificacionDAO notificacionDAO;
    private final CanalMensajeria canal;
    private final BuscadorChat chats;

    public AvisadorCliente(NotificacionDAO notificacionDAO, CanalMensajeria canal,
            BuscadorChat chats) {
        this.notificacionDAO = Objects.requireNonNull(notificacionDAO, "notificacionDAO");
        this.canal = Objects.requireNonNull(canal, "canal");
        this.chats = Objects.requireNonNull(chats, "chats");
    }

    /**
     * Entrega el aviso a su destinatario por todos los canales que tenga.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si no se puede guardar en el panel
     */
    public void avisar(Notificacion n) {
        crearNotificador(n.getDestinatario()).enviar(n);
    }

    /** Monta el Decorator: el panel siempre, y Telegram por fuera si hay chat. */
    private Notificador crearNotificador(Cliente c) {
        Notificador panel = new NotificadorPanel(notificacionDAO);
        return chats.chatDe(c)
                .filter(chat -> !chat.isBlank())
                .<Notificador>map(chat -> new DecoradorTelegram(panel, canal, chat))
                .orElse(panel);
    }
}
