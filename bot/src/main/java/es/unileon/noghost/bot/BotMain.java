package es.unileon.noghost.bot;

import es.unileon.noghost.config.Configuracion;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.ServicioDAO;
import java.sql.SQLException;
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

    static {
        // Una línea por mensaje: «2026-12-24 18:00:00 INFO Bot en marcha.»
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT %4$s %5$s%6$s%n");
    }

    private static final Logger LOG = Logger.getLogger(BotMain.class.getName());

    private BotMain() {
    }

    public static void main(String[] args) throws InterruptedException {
        Configuracion config = Configuracion.cargar();
        LOG.info("Arrancando el bot de NoGhost (PAYMENT_MODE=" + config.get("PAYMENT_MODE", "off") + ")");

        if (config.get("TELEGRAM_BOT_TOKEN") == null) {
            LOG.warning("TELEGRAM_BOT_TOKEN está vacío: de momento el bot no se conecta a Telegram.");
        }

        comprobarBaseDatos(new ServicioDAO(config));

        LOG.info("Bot en marcha. Se detiene con docker compose stop bot (o Ctrl+C).");
        // Mantiene vivo el proceso hasta que lo paren; aquí irá el bucle del bot de Telegram.
        Thread.currentThread().join();
    }

    private static void comprobarBaseDatos(ServicioDAO servicioDAO) {
        try {
            List<Servicio> servicios = servicioDAO.listarActivos();
            LOG.info("Base de datos accesible en " + servicioDAO.destino() + ": "
                    + servicios.size() + " servicios activos.");
        } catch (SQLException e) {
            LOG.warning("No se puede leer la base de datos en " + servicioDAO.destino() + ": "
                    + e.getMessage());
        }
    }
}
