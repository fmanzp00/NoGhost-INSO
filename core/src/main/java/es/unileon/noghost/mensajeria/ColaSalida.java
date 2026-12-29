package es.unileon.noghost.mensajeria;

import es.unileon.noghost.persistencia.NotificacionDAO;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * El canal de Telegram que usa la app (patrón outbox, RF-22): en lugar de llamar a Telegram,
 * deja el mensaje en la tabla {@code mensaje_saliente}. El bot lo recoge y lo envía con el
 * {@code CanalTelegram} real, así que la app no necesita el token ni conexión con Telegram.
 *
 * <p>Implementa la misma interfaz {@link CanalMensajeria} que el canal real, así que
 * {@link DecoradorTelegram} no sabe si envía en directo o deja el mensaje en la cola.
 */
public class ColaSalida implements CanalMensajeria {

    private final NotificacionDAO notificacionDAO;
    private final Clock reloj;

    public ColaSalida(NotificacionDAO notificacionDAO, Clock reloj) {
        this.notificacionDAO = Objects.requireNonNull(notificacionDAO, "notificacionDAO");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /**
     * Deja el mensaje en la cola para que el bot lo envíe.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si no se puede guardar
     */
    @Override
    public void enviar(String destinatario, String texto) {
        notificacionDAO.encolar(
                MensajeSaliente.telegram(destinatario, texto, LocalDateTime.now(reloj)));
    }
}
