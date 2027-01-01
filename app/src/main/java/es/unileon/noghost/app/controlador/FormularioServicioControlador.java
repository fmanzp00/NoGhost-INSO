package es.unileon.noghost.app.controlador;

import es.unileon.noghost.app.vista.ManejadorErrores;
import es.unileon.noghost.control.ControladorNegocio;
import es.unileon.noghost.negocio.Servicio;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;

/**
 * Controlador de la vista {@code formulario-servicio.fxml} (RF-08, CU-08): alta y, si se
 * llama a {@link #editar}, edición de un servicio.
 *
 * <p>Solo comprueba el formato de lo escrito; las reglas del negocio las decide
 * {@link ControladorNegocio}. Quien abre la ventana debe llamar a los dos métodos
 * {@code set} (y a {@code editar} si procede) antes de mostrarla.
 */
public class FormularioServicioControlador {

    private static final String ESTILO_CAMPO_ERRONEO = "-fx-border-color: #b3261e;";
    /** Número con coma o punto decimal; el signo y los decimales los juzga el negocio. */
    private static final Pattern NUMERO = Pattern.compile("-?\\d+([.,]\\d+)?");

    private static final int MAXIMO_NOMBRE = 100;
    private static final int MAXIMO_DESCRIPCION = 255;
    /** Sobra para cualquier precio o duración admisible. */
    private static final int MAXIMO_NUMERO = 12;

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
    private Label errorNombre;
    @FXML
    private Label errorPrecio;
    @FXML
    private Label errorDuracion;
    @FXML
    private Button botonGuardar;
    @FXML
    private Button botonCancelar;

    private ControladorNegocio controladorNegocio;
    private Runnable alGuardar;
    /** Identificador del servicio en edición, o {@code null} si es un alta. */
    private Long idEditado;

    @FXML
    private void initialize() {
        limitar(campoNombre, MAXIMO_NOMBRE);
        limitar(campoDescripcion, MAXIMO_DESCRIPCION);
        limitar(campoPrecio, MAXIMO_NUMERO);
        limitar(campoDuracion, MAXIMO_NUMERO);
    }

    /** Controlador de core con el que se guarda el servicio. */
    public void setControladorNegocio(ControladorNegocio controladorNegocio) {
        this.controladorNegocio = controladorNegocio;
    }

    /** Acción que se ejecuta cuando el servicio se ha guardado. */
    public void setAlGuardar(Runnable alGuardar) {
        this.alGuardar = alGuardar;
    }

    /** Pasa a modo edición con los datos actuales del servicio. */
    public void editar(Servicio s) {
        idEditado = s.id();
        campoNombre.setText(s.nombre());
        campoDescripcion.setText(s.descripcion());
        campoPrecio.setText(
                s.precio().setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ','));
        campoDuracion.setText(String.valueOf(s.duracionMin()));
        casillaActivo.setSelected(s.activo());
    }

    @FXML
    private void guardar() {
        String nombre = campoNombre.getText().strip();
        boolean correcto = marcar(campoNombre, errorNombre, nombre.isEmpty(),
                "Escribe el nombre.");

        String textoPrecio = campoPrecio.getText().strip();
        BigDecimal precio = leerPrecio(textoPrecio);
        correcto &= marcar(campoPrecio, errorPrecio, precio == null,
                "El precio debe ser un número, por ejemplo 12,50.");

        Integer duracion = leerEntero(campoDuracion.getText().strip());
        correcto &= marcar(campoDuracion, errorDuracion, duracion == null,
                "La duración debe ser un número entero de minutos.");

        botonGuardar.getScene().getWindow().sizeToScene();
        if (correcto) {
            enviar(nombre, campoDescripcion.getText(), precio, duracion,
                    casillaActivo.isSelected());
        }
    }

    @FXML
    private void cancelar() {
        cerrar();
    }

    private void enviar(String nombre, String descripcion, BigDecimal precio, int duracionMin,
            boolean activo) {
        setOcupado(true);
        Long id = idEditado;
        Task<Servicio> guardado = new Task<>() {
            @Override
            protected Servicio call() {
                if (id == null) {
                    return controladorNegocio.crearServicio(
                            nombre, descripcion, precio, duracionMin, activo);
                }
                return controladorNegocio.modificarServicio(
                        id, nombre, descripcion, precio, duracionMin, activo);
            }
        };
        guardado.setOnSucceeded(e -> {
            cerrar();
            alGuardar.run();
        });
        guardado.setOnFailed(e -> {
            setOcupado(false);
            ManejadorErrores.mostrar(guardado.getException());
        });

        Thread hilo = new Thread(guardado, "guardar-servicio");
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

    /** Muestra u oculta el error de un campo; devuelve {@code true} si el campo es correcto. */
    private static boolean marcar(Control campo, Label etiqueta, boolean erroneo,
            String mensaje) {
        campo.setStyle(erroneo ? ESTILO_CAMPO_ERRONEO : "");
        etiqueta.setText(erroneo ? mensaje : "");
        etiqueta.setVisible(erroneo);
        etiqueta.setManaged(erroneo);
        return !erroneo;
    }

    /** No deja escribir ni pegar más caracteres de los indicados. */
    private static void limitar(TextInputControl campo, int maximo) {
        campo.setTextFormatter(new TextFormatter<String>(cambio -> {
            String texto = cambio.getControlNewText();
            return texto.codePointCount(0, texto.length()) <= maximo ? cambio : null;
        }));
    }

    private static BigDecimal leerPrecio(String texto) {
        return NUMERO.matcher(texto).matches() ? new BigDecimal(texto.replace(',', '.')) : null;
    }

    private static Integer leerEntero(String texto) {
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
