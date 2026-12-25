package es.unileon.noghost.app.controlador;

import es.unileon.noghost.app.vista.ManejadorErrores;
import es.unileon.noghost.control.ControladorNegocio;
import es.unileon.noghost.negocio.Servicio;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/**
 * Controlador de la vista {@code alta-servicio.fxml} (RF-08, CU-08).
 *
 * <p>Solo comprueba el formato de lo escrito; las reglas del negocio las decide
 * {@link ControladorNegocio}. Quien abre la ventana debe llamar a los dos métodos
 * {@code set} antes de mostrarla.
 */
public class AltaServicioControlador {

    private static final String ESTILO_CAMPO_ERRONEO = "-fx-border-color: #b3261e;";
    /** Número con coma o punto decimal; el signo y los decimales los juzga el negocio. */
    private static final Pattern NUMERO = Pattern.compile("-?\\d+([.,]\\d+)?");

    @FXML
    private TextField campoNombre;
    @FXML
    private TextArea campoDescripcion;
    @FXML
    private TextField campoPrecio;
    @FXML
    private TextField campoDuracion;
    @FXML
    private CheckBox casillaActivo;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonGuardar;
    @FXML
    private Button botonCancelar;

    private ControladorNegocio controladorNegocio;
    private Runnable alGuardar;

    /** Controlador de core con el que se da de alta el servicio. */
    public void setControladorNegocio(ControladorNegocio controladorNegocio) {
        this.controladorNegocio = controladorNegocio;
    }

    /** Acción que se ejecuta cuando el servicio se ha guardado. */
    public void setAlGuardar(Runnable alGuardar) {
        this.alGuardar = alGuardar;
    }

    @FXML
    private void guardar() {
        List<String> errores = new ArrayList<>();

        String nombre = campoNombre.getText().strip();
        marcar(campoNombre, nombre.isEmpty(), "Escribe el nombre.", errores);

        String textoPrecio = campoPrecio.getText().strip();
        boolean precioValido = NUMERO.matcher(textoPrecio).matches();
        marcar(campoPrecio, !precioValido,
                "El precio debe ser un número, por ejemplo 12,50.", errores);

        Integer duracion = leerEntero(campoDuracion.getText().strip());
        marcar(campoDuracion, duracion == null,
                "La duración debe ser un número entero de minutos.", errores);

        etiquetaError.setText(String.join("\n", errores));
        if (!errores.isEmpty()) {
            botonGuardar.getScene().getWindow().sizeToScene();
            return;
        }
        enviar(nombre, campoDescripcion.getText(),
                new BigDecimal(textoPrecio.replace(',', '.')), duracion, casillaActivo.isSelected());
    }

    @FXML
    private void cancelar() {
        cerrar();
    }

    private void enviar(String nombre, String descripcion, BigDecimal precio, int duracionMin,
            boolean activo) {
        setOcupado(true);
        Task<Servicio> alta = new Task<>() {
            @Override
            protected Servicio call() {
                return controladorNegocio.crearServicio(
                        nombre, descripcion, precio, duracionMin, activo);
            }
        };
        alta.setOnSucceeded(e -> {
            cerrar();
            alGuardar.run();
        });
        alta.setOnFailed(e -> {
            setOcupado(false);
            ManejadorErrores.mostrar(alta.getException());
        });

        Thread hilo = new Thread(alta, "alta-servicio");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void setOcupado(boolean ocupado) {
        botonGuardar.setDisable(ocupado);
        botonCancelar.setDisable(ocupado);
    }

    private void cerrar() {
        botonCancelar.getScene().getWindow().hide();
    }

    private static void marcar(Control campo, boolean erroneo, String mensaje,
            List<String> errores) {
        campo.setStyle(erroneo ? ESTILO_CAMPO_ERRONEO : "");
        if (erroneo) {
            errores.add(mensaje);
        }
    }

    private static Integer leerEntero(String texto) {
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
