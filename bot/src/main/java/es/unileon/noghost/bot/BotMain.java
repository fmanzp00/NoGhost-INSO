package es.unileon.noghost.bot;

import es.unileon.noghost.comunes.ConfiguracionLog;
import es.unileon.noghost.comunes.ConfiguracionSistema;
import es.unileon.noghost.comunes.IntegracionException;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.control.ControladorCitasImpl;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.control.ControladorTelegram;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.ServicioDAO;
import java.time.Clock;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Arranque del bot de Telegram de NoGhost (PT3.E): monta {@link CanalTelegram} (Adapter) y
 * {@link DespachadorBot} (Command) y atiende mensajes con tolerancia a fallos por actualización.
 */
public final class BotMain {

    private static final Logger LOG = Logger.getLogger(BotMain.class.getName());
    private static final int TIMEOUT_POLLING_SEGUNDOS = 25;
    private static final long PAUSA_TRAS_ERROR_MS = 3000L;

    private BotMain() {
    }

    public static void main(String[] args) throws InterruptedException {
        ConfiguracionLog.iniciar("bot");
        ConfiguracionSistema config = ConfiguracionSistema.getInstancia();
        LOG.info("Arrancando el bot de NoGhost (PAYMENT_MODE=" + config.get("PAYMENT_MODE", "off") + ")");

        comprobarBaseDatos(new ServicioDAO());

        String token = config.get("TELEGRAM_BOT_TOKEN");
        CanalTelegram canal = new CanalTelegram(token);
        if (!canal.estaDisponible()) {
            LOG.warning("TELEGRAM_BOT_TOKEN está vacío: el bot queda en espera sin conectarse a Telegram.");
            Thread.currentThread().join();
            return;
        }

        DespachadorBot despachador = crearDespachadorPorDefecto();
        LOG.info("Bot conectado a Telegram. Esperando mensajes…");
        buclePolling(canal, despachador);
    }

    static DespachadorBot crearDespachadorPorDefecto() {
        ControladorTelegram controladorTelegram = new ControladorTelegram();
        GestorConversacionBot conversacion = new GestorConversacionBot(
                controladorTelegram,
                ControladorReservas::new,
                new ControladorCitasImpl(),
                Clock.systemDefaultZone());

        Comando ayuda = m -> "Bienvenido a NoGhost.\n"
                + "Órdenes disponibles:\n"
                + "/login <correo o teléfono> <contraseña> - Vincular tu cuenta\n"
                + "/reservar - Pedir una nueva cita paso a paso\n"
                + "/citas - Consultar tus citas\n"
                + "/cancelar - Cancelar una cita pendiente\n"
                + "/desvincular - Desvincular este chat\n"
                + "/ayuda - Mostrar esta ayuda";

        return new DespachadorBot()
                .registrar("/start", ayuda)
                .registrar("/ayuda", ayuda)
                .registrar("/login", new ComandoLogin(controladorTelegram))
                .registrar("/desvincular", new ComandoDesvincular(controladorTelegram))
                .registrar("/reservar", conversacion::iniciarReserva)
                .registrar("/citas", conversacion::listarMisCitas)
                .registrar("/cancelar", conversacion::iniciarCancelacion)
                .registrarManejadorTextoLibre(conversacion::continuarConversacion);
    }

    private static void buclePolling(CanalTelegram canal, DespachadorBot despachador) {
        long siguienteOffset = 0;
        while (!Thread.currentThread().isInterrupted()) {
            try {
                List<ActualizacionTelegram> actualizaciones =
                        canal.obtenerActualizaciones(siguienteOffset, TIMEOUT_POLLING_SEGUNDOS);
                for (ActualizacionTelegram actualizacion : actualizaciones) {
                    siguienteOffset = Math.max(siguienteOffset, actualizacion.updateId() + 1);
                    atenderConAislamiento(canal, despachador, actualizacion);
                }
            } catch (IntegracionException e) {
                LOG.log(Level.WARNING, "Error temporal consultando Telegram; reintentando.", e);
                dormir(PAUSA_TRAS_ERROR_MS);
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "Error inesperado en el bucle de Telegram; continuando.", e);
                dormir(PAUSA_TRAS_ERROR_MS);
            }
        }
    }

    private static void atenderConAislamiento(
            CanalTelegram canal, DespachadorBot despachador, ActualizacionTelegram actualizacion) {
        try {
            despachador.atender(actualizacion.chatId(), actualizacion.texto(), canal);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "No se pudo responder al chat " + actualizacion.chatId(), e);
        }
    }

    private static void dormir(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void comprobarBaseDatos(ServicioDAO servicioDAO) {
        try {
            List<Servicio> servicios = servicioDAO.listarActivos();
            LOG.info("Base de datos accesible en " + servicioDAO.destino() + ": "
                    + servicios.size() + " servicios activos.");
        } catch (PersistenciaException e) {
            LOG.warning("El bot sigue en marcha, pero sin base de datos de momento.");
        }
    }
}
