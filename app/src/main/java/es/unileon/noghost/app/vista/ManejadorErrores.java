package es.unileon.noghost.app.vista;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import javafx.application.Platform;

/**
 * Punto único de tratamiento de errores de la aplicación: guarda el detalle en el log y
 * muestra al usuario un diálogo sin texto técnico.
 */
public final class ManejadorErrores {

    private static final Logger LOG = Logger.getLogger("es.unileon.noghost");
    private static final String FICHERO_LOG = "logs/noghost-app.log";

    private static boolean instalado;
    private static FileHandler ficheroLog;

    private ManejadorErrores() {
    }

    /** Abre el fichero de log y recoge las excepciones no capturadas. Solo actúa una vez. */
    public static synchronized void instalar() {
        if (instalado) {
            return;
        }
        try {
            Files.createDirectories(Path.of(FICHERO_LOG).getParent());
            ficheroLog = new FileHandler(FICHERO_LOG, true);
            ficheroLog.setEncoding("UTF-8");
            ficheroLog.setFormatter(new SimpleFormatter());
            LOG.addHandler(ficheroLog);
        } catch (IOException | SecurityException e) {
            LOG.log(Level.WARNING, "No se pudo crear el fichero de log " + FICHERO_LOG, e);
        }
        Thread.setDefaultUncaughtExceptionHandler((hilo, e) -> mostrar(e));
        instalado = true;
    }

    /** Registra el error y avisa al usuario. Se puede llamar desde cualquier hilo. */
    public static void mostrar(Throwable error) {
        mostrar(error, null);
    }

    /**
     * Registra el error y avisa al usuario. Se puede llamar desde cualquier hilo.
     *
     * @param reintento acción que repite lo que ha fallado, o {@code null} si no se puede
     */
    public static void mostrar(Throwable error, Runnable reintento) {
        MensajeError mensaje = MensajeError.de(error);
        Level nivel = mensaje.tipo() == MensajeError.Tipo.AVISO ? Level.INFO : Level.SEVERE;
        LOG.log(nivel, mensaje.titulo(), error);
        try {
            Platform.runLater(() -> mostrarDialogo(mensaje, reintento));
        } catch (IllegalStateException e) {
            LOG.warning("JavaFX no está arrancado: no se muestra el diálogo de error");
        }
    }

    private static void mostrarDialogo(MensajeError mensaje, Runnable reintento) {
        boolean repetir = false;
        try {
            if (mensaje.tipo() == MensajeError.Tipo.AVISO) {
                Dialogos.aviso(mensaje.titulo(), mensaje.texto());
            } else if (mensaje.tipo() == MensajeError.Tipo.REINTENTABLE && reintento != null) {
                repetir = Dialogos.reintentar(mensaje.titulo(), mensaje.texto());
            } else {
                Dialogos.error(mensaje.titulo(), mensaje.texto());
            }
        } catch (RuntimeException e) {
            // No se vuelve a llamar a mostrar(): si falla el propio diálogo sería un bucle.
            LOG.log(Level.SEVERE, "No se pudo mostrar el diálogo de error", e);
        }
        // Fuera del try: los errores del reintento siguen el camino normal.
        if (repetir) {
            reintento.run();
        }
    }
}
