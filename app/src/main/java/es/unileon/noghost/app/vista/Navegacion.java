package es.unileon.noghost.app.vista;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Cambia lo que muestra la ventana: la pantalla de inicio de sesión o la ventana principal.
 *
 * <p>Al cambiar, se sustituye la escena entera, así que tras cerrar sesión no queda ninguna vista
 * anterior a la que volver (CU-44).
 */
public class Navegacion {

    /** Lo que se ve debajo de la barra de sesión al entrar. */
    static final String CONTENIDO_PRINCIPAL = "servicios.fxml";

    private final Stage ventana;

    public Navegacion(Stage ventana) {
        this.ventana = ventana;
    }

    /** Pantalla de inicio de sesión (CU-01). */
    public void mostrarLogin() {
        FXMLLoader cargador = cargador("login.fxml");
        Parent raiz = cargar(cargador);
        cargador.<VistaLogin>getController().setNavegacion(this);

        ventana.setTitle("NoGhost · Iniciar sesión");
        ventana.setScene(new Scene(raiz, 420, 400));
        ventana.centerOnScreen();
    }

    /** Ventana principal del usuario que acaba de iniciar sesión. */
    public void mostrarPrincipal() {
        FXMLLoader cargador = cargador("ventana-principal.fxml");
        Parent raiz = cargar(cargador);
        Parent contenido = cargar(cargador(CONTENIDO_PRINCIPAL));
        cargador.<VistaPrincipal>getController().mostrar(this, contenido);

        ventana.setTitle("NoGhost");
        ventana.setScene(new Scene(raiz, 1024, 680));
        ventana.centerOnScreen();
    }

    private static FXMLLoader cargador(String fxml) {
        URL recurso = Navegacion.class.getResource(fxml);
        if (recurso == null) {
            throw new IllegalStateException("No se encuentra la vista " + fxml);
        }
        return new FXMLLoader(recurso);
    }

    private static Parent cargar(FXMLLoader cargador) {
        try {
            return cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se puede cargar " + cargador.getLocation(), e);
        }
    }
}
