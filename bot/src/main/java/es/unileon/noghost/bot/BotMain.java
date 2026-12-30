package es.unileon.noghost.bot;

import es.unileon.noghost.comunes.ConfiguracionLog;
import es.unileon.noghost.comunes.ConfiguracionSistema;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.ServicioDAO;
import java.util.List;
import java.util.logging.Logger;

/**
 * Arranque del bot de Telegram de NoGhost.
 *
 * <p>Fase 0: solo arranca, escribe en el log, comprueba que llega a la base de datos y se
 * queda en marcha hasta que lo paren (docker compose stop / Ctrl+C).
 * TODO: conectar con la Telegram Bot API (TELEGRAM_BOT_TOKEN).
 */
public final class BotMain {

    private static final Logger LOG = Logger.getLogger(BotMain.class.getName());

    private BotMain() {
    }

    public static void main(String[] args) throws InterruptedException {
        ConfiguracionLog.iniciar("bot");
        ConfiguracionSistema config = ConfiguracionSistema.getInstancia();
        LOG.info("Arrancando el bot de NoGhost (PAYMENT_MODE=" + config.get("PAYMENT_MODE", "off") + ")");

        if (config.get("TELEGRAM_BOT_TOKEN") == null) {
            LOG.warning("TELEGRAM_BOT_TOKEN está vacío: de momento el bot no se conecta a Telegram.");
        }

        comprobarBaseDatos(new ServicioDAO());

        LOG.info("Bot en marcha. Se detiene con docker compose stop bot (o Ctrl+C).");
        // Mantiene vivo el proceso hasta que lo paren; aquí irá el bucle del bot de Telegram.
        Thread.currentThread().join();
    }

    private static void comprobarBaseDatos(ServicioDAO servicioDAO) {
        try {
            List<Servicio> servicios = servicioDAO.listarActivos();
            LOG.info("Base de datos accesible en " + servicioDAO.destino() + ": "
                    + servicios.size() + " servicios activos.");
        } catch (PersistenciaException e) {
            // El detalle ya está en el log (GestorConexiones / DAOBase).
            LOG.warning("El bot sigue en marcha, pero sin base de datos de momento.");
        }
    }
}
