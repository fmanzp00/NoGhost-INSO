package es.unileon.noghost.mensajeria;

import es.unileon.noghost.persistencia.NotificacionDAO;
import java.util.Objects;

/**
 * Componente base del Decorator: guarda el aviso en el panel de avisos del cliente, que es la
 * tabla {@code notificacion}. Todo aviso pasa por aquí, tenga o no Telegram el cliente.
 */
public class NotificadorPanel implements Notificador {

    private final NotificacionDAO notificacionDAO;

    public NotificadorPanel(NotificacionDAO notificacionDAO) {
        this.notificacionDAO = Objects.requireNonNull(notificacionDAO, "notificacionDAO");
    }

    @Override
    public void enviar(Notificacion n) {
        notificacionDAO.guardar(Objects.requireNonNull(n, "n"));
    }
}
