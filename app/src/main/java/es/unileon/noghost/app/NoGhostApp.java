package es.unileon.noghost.app;

import es.unileon.noghost.comunes.ConfiguracionLog;
import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Punto de entrada de la aplicación de escritorio de NoGhost.
 *
 * <p>Se lanza con {@code mvn -pl app javafx:run}. Desde el IDE, usar {@link Lanzador}.
 */
public class NoGhostApp extends Application {

    /** Lo llama JavaFX antes de {@link #start(Stage)}: prepara el log en consola y fichero. */
    @Override
    public void init() {
        ConfiguracionLog.iniciar("app");
    }

    @Override
    public void start(Stage ventana) throws IOException {
        FXMLLoader cargador = new FXMLLoader(NoGhostApp.class.getResource("vista/servicios.fxml"));
        Parent raiz = cargador.load();

        ventana.setTitle("NoGhost · Servicios");
        ventana.setScene(new Scene(raiz, 640, 420));
        ventana.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
