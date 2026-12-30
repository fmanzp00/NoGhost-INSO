package es.unileon.noghost.app;

import es.unileon.noghost.app.vista.ManejadorErrores;
import es.unileon.noghost.app.vista.Navegacion;
import es.unileon.noghost.comunes.ConfiguracionLog;
import es.unileon.noghost.mensajeria.AvisadorCliente;
import es.unileon.noghost.reservas.PublicadorEventos;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Punto de entrada de la aplicación de escritorio de NoGhost.
 *
 * <p>Se lanza con {@code mvn -pl app javafx:run}. Desde el IDE, usar {@link Lanzador}.
 */
public class NoGhostApp extends Application {

    /**
     * Lo llama JavaFX antes de {@link #start(Stage)}: prepara el log en consola y fichero, y
     * suscribe los avisos al cliente a los cambios de cita (RF-22, Observer).
     */
    @Override
    public void init() {
        ConfiguracionLog.iniciar("app");
        PublicadorEventos.getInstancia().suscribir(AvisadorCliente.porDefecto());
    }

    /**
     * Lo primero que se ve es la pantalla de inicio de sesión (RF-01). Antes instala el manejador
     * global de errores, para que las excepciones no capturadas se avisen sin mostrar trazas.
     */
    @Override
    public void start(Stage ventana) {
        ManejadorErrores.instalar();
        new Navegacion(ventana).mostrarLogin();
        ventana.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
