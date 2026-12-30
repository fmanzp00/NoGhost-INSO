package es.unileon.noghost.comunes;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Prepara el log (java.util.logging) de la app o del bot: una línea por mensaje, en consola
 * y en un fichero {@code logs/noghost-<aplicacion>.0.log} que rota al llegar a 1 MB (se
 * guardan 3). La carpeta se cambia con {@code LOG_DIR} en el .env.
 *
 * <p>Regla del equipo: nunca se escriben en el log contraseñas, tokens ni datos de tarjetas.
 *
 * <p>Se llama una vez al arrancar: {@code ConfiguracionLog.iniciar("app")} o
 * {@code ConfiguracionLog.iniciar("bot")}.
 */
public final class ConfiguracionLog {

    private static final int TAMANO_MAXIMO_BYTES = 1_000_000;
    private static final int FICHEROS_ROTADOS = 3;

    private static boolean iniciado;

    private ConfiguracionLog() {
    }

    /**
     * Sustituye la salida por defecto por consola + fichero. Si no puede crear el fichero,
     * avisa y sigue solo con la consola (la aplicación no se cae por el log).
     *
     * @param aplicacion «app» o «bot»: da nombre al fichero
     */
    public static synchronized void iniciar(String aplicacion) {
        if (iniciado) {
            return;
        }
        iniciado = true;

        Logger raiz = Logger.getLogger("");
        for (Handler manejador : raiz.getHandlers()) {
            raiz.removeHandler(manejador);
        }
        Formatter formato = new FormatoLinea();

        ConsoleHandler consola = new ConsoleHandler();
        consola.setFormatter(formato);
        raiz.addHandler(consola);

        Logger log = Logger.getLogger(ConfiguracionLog.class.getName());
        String carpeta = ConfiguracionSistema.getInstancia().get("LOG_DIR", "logs");
        try {
            Path directorio = Files.createDirectories(Path.of(carpeta)).toAbsolutePath();
            String patron = directorio.resolve("noghost-" + aplicacion + ".%g.log").toString();
            FileHandler fichero = new FileHandler(
                    patron, TAMANO_MAXIMO_BYTES, FICHEROS_ROTADOS, true);
            fichero.setEncoding("UTF-8");
            fichero.setFormatter(formato);
            raiz.addHandler(fichero);
            log.info("Log de NoGhost (" + aplicacion + ") en " + directorio);
        } catch (IOException | RuntimeException e) {
            log.warning("No se puede escribir el log en «" + carpeta + "» (" + e.getMessage()
                    + "). Solo se registra en la consola.");
        }
    }

    /** «2026-12-24 18:00:00 INFO    GestorConexiones: mensaje», más la traza si la hay. */
    static final class FormatoLinea extends Formatter {

        private static final DateTimeFormatter FECHA =
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

        @Override
        public String format(LogRecord registro) {
            String origen = registro.getLoggerName() == null ? ""
                    : registro.getLoggerName().substring(
                            registro.getLoggerName().lastIndexOf('.') + 1);
            StringBuilder linea = new StringBuilder()
                    .append(FECHA.format(Instant.ofEpochMilli(registro.getMillis())))
                    .append(' ')
                    .append(String.format("%-7s", registro.getLevel().getName()))
                    .append(' ')
                    .append(origen)
                    .append(": ")
                    .append(formatMessage(registro))
                    .append(System.lineSeparator());
            if (registro.getThrown() != null) {
                StringWriter traza = new StringWriter();
                registro.getThrown().printStackTrace(new PrintWriter(traza));
                linea.append(traza);
            }
            return linea.toString();
        }
    }
}
