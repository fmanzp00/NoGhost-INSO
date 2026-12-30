package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorAcceso;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Controlador de la vista {@code login.fxml}: pantalla de inicio de sesión (RF-01, CU-01).
 *
 * <p>La comprobación va en un hilo aparte (bcrypt tarda unos 0,2 s y la base de datos puede
 * tardar más) para que la ventana no se congele. Los errores se muestran en la propia pantalla.
 */
public class VistaLogin {

    private static final Logger LOG = Logger.getLogger(VistaLogin.class.getName());

    static final String SIN_CONEXION = "No se puede conectar con la base de datos. "
            + "Comprueba que está en marcha («docker compose up -d db») y vuelve a intentarlo.";
    static final String ERROR_INESPERADO = "Ha ocurrido un error inesperado. "
            + "Vuelve a intentarlo y, si se repite, avisa al administrador.";

    @FXML
    private TextField campoIdentificador;
    @FXML
    private PasswordField campoClave;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonEntrar;
    @FXML
    private Hyperlink enlaceRegistro;

    private final ControladorAcceso controlador = new ControladorAcceso();
    private Navegacion navegacion;

    void setNavegacion(Navegacion navegacion) {
        this.navegacion = navegacion;
    }

    /** Muestra un aviso al abrir la pantalla, o nada si es {@code null}. */
    void mostrarAviso(String aviso) {
        mostrarError(aviso);
    }

    @FXML
    private void initialize() {
        mostrarError(null);
        Platform.runLater(campoIdentificador::requestFocus);
    }

    @FXML
    private void entrar() {
        String identificador = campoIdentificador.getText();
        String clave = campoClave.getText();
        ocupado(true);
        mostrarError(null);

        // Devuelve si el cliente tiene que aceptar antes la privacidad (RF-41).
        Task<Boolean> comprobacion = new Task<>() {
            @Override
            protected Boolean call() {
                controlador.iniciarSesion(identificador, clave);
                return controlador.debeAceptarCondiciones();
            }
        };
        comprobacion.setOnSucceeded(e -> {
            campoClave.clear();
            if (comprobacion.getValue()) {
                navegacion.mostrarPrivacidad();
            } else {
                navegacion.mostrarPrincipal();
            }
        });
        comprobacion.setOnFailed(e -> {
            ocupado(false);
            campoClave.clear();
            mostrarError(mensajePara(comprobacion.getException()));
            if (campoIdentificador.getText().isBlank()) {
                campoIdentificador.requestFocus();
            } else {
                campoClave.requestFocus();
            }
        });

        Thread hilo = new Thread(comprobacion, "inicio-sesion");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** Alta de un cliente nuevo (RF-06, CU-06). */
    @FXML
    private void registrarse() {
        navegacion.mostrarRegistro();
    }

    /** Texto para el usuario según el tipo de error. */
    private static String mensajePara(Throwable error) {
        if (error instanceof ReglaNegocioException) {
            return error.getMessage();
        }
        if (error instanceof PersistenciaException) {
            LOG.log(Level.WARNING, "Inicio de sesión sin base de datos", error);
            return SIN_CONEXION;
        }
        LOG.log(Level.SEVERE, "Error inesperado al iniciar sesión", error);
        return ERROR_INESPERADO;
    }

    private void ocupado(boolean ocupado) {
        botonEntrar.setDisable(ocupado);
        botonEntrar.setText(ocupado ? "Comprobando…" : "Entrar");
        campoIdentificador.setDisable(ocupado);
        campoClave.setDisable(ocupado);
        enlaceRegistro.setDisable(ocupado);
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }
}
