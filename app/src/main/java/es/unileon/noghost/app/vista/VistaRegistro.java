package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorRegistro;
import es.unileon.noghost.control.SolicitudRegistro;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Controlador de la vista {@code registro.fxml}: formulario de alta de cliente (RF-06, CU-06).
 *
 * <p>Comprueba los datos en un hilo aparte (consulta la BD y cifra la contraseña) y, si son
 * correctos, pasa a las condiciones de privacidad. Todavía no guarda nada.
 */
public class VistaRegistro {

    private static final Logger LOG = Logger.getLogger(VistaRegistro.class.getName());

    @FXML
    private TextField campoNombre;
    @FXML
    private TextField campoApellidos;
    @FXML
    private TextField campoTelefono;
    @FXML
    private TextField campoCorreo;
    @FXML
    private PasswordField campoClave;
    @FXML
    private PasswordField campoRepeticion;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonContinuar;

    private final ControladorRegistro controlador;
    private Navegacion navegacion;

    VistaRegistro(ControladorRegistro controlador) {
        this.controlador = controlador;
    }

    void setNavegacion(Navegacion navegacion) {
        this.navegacion = navegacion;
    }

    @FXML
    private void initialize() {
        mostrarError(null);
        Platform.runLater(campoNombre::requestFocus);
    }

    @FXML
    private void continuar() {
        String nombre = campoNombre.getText();
        String apellidos = campoApellidos.getText();
        String telefono = campoTelefono.getText();
        String correo = campoCorreo.getText();
        String clave = campoClave.getText();
        String repeticion = campoRepeticion.getText();
        ocupado(true);
        mostrarError(null);

        Task<SolicitudRegistro> comprobacion = new Task<>() {
            @Override
            protected SolicitudRegistro call() {
                return controlador.comprobar(nombre, apellidos, telefono, correo, clave,
                        repeticion);
            }
        };
        comprobacion.setOnSucceeded(e -> {
            limpiarClaves();
            navegacion.mostrarPrivacidadAlta(controlador, comprobacion.getValue());
        });
        comprobacion.setOnFailed(e -> {
            ocupado(false);
            Throwable error = comprobacion.getException();
            if (error instanceof ReglaNegocioException) {
                mostrarError(error.getMessage());
            } else if (error instanceof PersistenciaException) {
                LOG.log(Level.WARNING, "Registro sin base de datos", error);
                mostrarError(VistaLogin.SIN_CONEXION);
            } else {
                LOG.log(Level.SEVERE, "Error inesperado al comprobar el registro", error);
                mostrarError(VistaLogin.ERROR_INESPERADO);
            }
        });

        Thread hilo = new Thread(comprobacion, "registro");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** CU-06 7b: deja el alta sin guardar nada. */
    @FXML
    private void volver() {
        limpiarClaves();
        navegacion.mostrarLogin();
    }

    private void limpiarClaves() {
        campoClave.clear();
        campoRepeticion.clear();
    }

    private void ocupado(boolean ocupado) {
        botonContinuar.setDisable(ocupado);
        botonContinuar.setText(ocupado ? "Comprobando…" : "Continuar");
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }
}
