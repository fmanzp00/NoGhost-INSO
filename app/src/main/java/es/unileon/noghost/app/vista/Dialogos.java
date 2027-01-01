package es.unileon.noghost.app.vista;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.Region;
import javafx.stage.Window;

/**
 * Diálogos comunes de la aplicación, con los botones en español.
 *
 * <p>Todos los métodos deben llamarse en el hilo de JavaFX y bloquean hasta que se cierran.
 */
public final class Dialogos {

    private Dialogos() {
    }

    /** Avisa de algo que el usuario puede corregir. */
    public static void aviso(String titulo, String texto) {
        crear(Alert.AlertType.WARNING, titulo, texto, botonAceptar()).showAndWait();
    }

    /** Informa de un error. */
    public static void error(String titulo, String texto) {
        crear(Alert.AlertType.ERROR, titulo, texto, botonAceptar()).showAndWait();
    }

    /** Ofrece repetir lo que ha fallado; devuelve {@code true} si se pulsa Reintentar. */
    public static boolean reintentar(String titulo, String texto) {
        ButtonType reintentar = new ButtonType("Reintentar", ButtonData.OK_DONE);
        ButtonType cerrar = new ButtonType("Cerrar", ButtonData.CANCEL_CLOSE);
        Alert alerta = crear(Alert.AlertType.WARNING, titulo, texto, reintentar, cerrar);
        return alerta.showAndWait().filter(reintentar::equals).isPresent();
    }

    /**
     * Pide confirmación antes de una acción; Cancelar es el botón por defecto.
     *
     * @param accion texto del botón que confirma
     * @return {@code true} solo si se pulsa el botón de la acción
     */
    public static boolean confirmar(String titulo, String pregunta, String accion) {
        ButtonType confirmar = new ButtonType(accion, ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonData.CANCEL_CLOSE);
        Alert alerta = crear(Alert.AlertType.CONFIRMATION, titulo, pregunta, confirmar, cancelar);
        ((Button) alerta.getDialogPane().lookupButton(confirmar)).setDefaultButton(false);
        ((Button) alerta.getDialogPane().lookupButton(cancelar)).setDefaultButton(true);
        return alerta.showAndWait().filter(confirmar::equals).isPresent();
    }

    private static ButtonType botonAceptar() {
        return new ButtonType("Aceptar", ButtonData.OK_DONE);
    }

    private static Alert crear(
            Alert.AlertType tipo, String titulo, String texto, ButtonType... botones) {
        Alert alerta = new Alert(tipo, texto, botones);
        alerta.setTitle("NoGhost");
        alerta.setHeaderText(titulo);
        alerta.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        Window.getWindows().stream()
                .filter(Window::isFocused)
                .findFirst()
                .ifPresent(alerta::initOwner);
        return alerta;
    }
}
