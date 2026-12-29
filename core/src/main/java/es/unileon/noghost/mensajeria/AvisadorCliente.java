package es.unileon.noghost.mensajeria;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.persistencia.CitaDAO;
import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.persistencia.TelegramVinculacionDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.ObservadorCita;
import es.unileon.noghost.usuarios.Cliente;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Punto de entrada de los avisos al cliente (RF-22). Decide con qué {@link Notificador} se
 * entrega cada aviso: siempre el panel y, si el cliente tiene el chat vinculado, Telegram
 * envolviéndolo (patrón Decorator). Quien avisa no sabe nada de canales.
 *
 * <p>También es un {@link ObservadorCita} (patrón Observer): cuando el personal del local
 * cancela, cambia de hora o modifica una cita, avisa al cliente sin que el controlador que hizo
 * el cambio sepa que existen los avisos.
 */
public class AvisadorCliente implements ObservadorCita {

    private static final Logger LOG = Logger.getLogger(AvisadorCliente.class.getName());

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
    private final Function<Long, Optional<Cita>> buscarCita;
    private final Clock reloj;

    public AvisadorCliente(NotificacionDAO notificacionDAO, CanalMensajeria canal,
            BuscadorChat chats, Function<Long, Optional<Cita>> buscarCita, Clock reloj) {
        this.notificacionDAO = Objects.requireNonNull(notificacionDAO, "notificacionDAO");
        this.canal = Objects.requireNonNull(canal, "canal");
        this.chats = Objects.requireNonNull(chats, "chats");
        this.buscarCita = Objects.requireNonNull(buscarCita, "buscarCita");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /**
     * El de la app: el panel en la BD y Telegram a través de la cola de salida, resolviendo el
     * chat vinculado de cada cliente (RF-18).
     */
    public static AvisadorCliente porDefecto() {
        NotificacionDAO notificaciones = new NotificacionDAO();
        CitaDAO citas = new CitaDAO();
        TelegramVinculacionDAO vinculaciones = new TelegramVinculacionDAO();
        Clock reloj = Clock.systemDefaultZone();
        BuscadorChat buscador = cliente -> {
            if (cliente == null || cliente.getId() == null) {
                return Optional.empty();
            }
            try {
                return vinculaciones.buscarChatPorCliente(cliente.getId());
            } catch (PersistenciaException e) {
                return Optional.empty();
            }
        };
        return new AvisadorCliente(notificaciones, new ColaSalida(notificaciones, reloj),
                buscador, citas::buscar, reloj);
    }

    /**
     * Entrega el aviso a su destinatario por todos los canales que tenga.
     *
     * @throws es.unileon.noghost.comunes.PersistenciaException si no se puede guardar en el panel
     */
    public void avisar(Notificacion n) {
        crearNotificador(n.getDestinatario()).enviar(n);
    }

    /**
     * RF-22: solo avisa de los cambios que hace el local. Si el cambio lo hizo el propio
     * cliente, ya lo sabe; y la inasistencia o el perdón tienen sus propios avisos.
     */
    @Override
    public void actualizar(EventoCita e) {
        if (!e.porLocal() || !AvisoCambioCita.CAMBIOS.contains(e.tipo())) {
            return;
        }
        Optional<Cita> cita = buscarCita.apply(e.idCita());
        if (cita.isEmpty()) {
            LOG.warning(() -> "No se avisa del cambio de la cita " + e.idCita()
                    + ": ya no está en la BD");
            return;
        }
        avisar(crearNotificacion(e, cita.get()));
    }

    private Notificacion crearNotificacion(EventoCita e, Cita cita) {
        return new AvisoCambioCita(e.destinatario(), LocalDateTime.now(reloj), cita, e.tipo(),
                e.motivo());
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
