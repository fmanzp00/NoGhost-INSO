package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorAcceso;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;

/**
 * Controlador de la vista {@code privacidad.fxml}: el cliente acepta las condiciones de privacidad
 * y de penalización la primera vez que entra (RF-41, CU-41). Sin aceptarlas no puede continuar.
 */
public class VistaPrivacidad {

    private static final Logger LOG = Logger.getLogger(VistaPrivacidad.class.getName());

    static final String RECHAZADAS = "Sin aceptar las condiciones de privacidad no puedes usar "
            + "NoGhost. Puedes aceptarlas la próxima vez que entres.";

    @FXML
    private Label etiquetaCargo;
    @FXML
    private CheckBox casillaAcepto;
    @FXML
    private Button botonAceptar;
    @FXML
    private Label etiquetaError;

    private final ControladorAcceso controlador = new ControladorAcceso();
    private Navegacion navegacion;

    void setNavegacion(Navegacion navegacion) {
        this.navegacion = navegacion;
    }

    @FXML
    private void initialize() {
        boolean cargo = controlador.incluyeCondicionesDeCargo();
        etiquetaCargo.setVisible(cargo);
        etiquetaCargo.setManaged(cargo);
        botonAceptar.disableProperty().bind(casillaAcepto.selectedProperty().not());
        mostrarError(null);
    }

    @FXML
    private void aceptar() {
        boolean aceptadas = casillaAcepto.isSelected();
        botonAceptar.disableProperty().unbind();
        botonAceptar.setDisable(true);
        mostrarError(null);

        Task<Void> guardado = new Task<>() {
            @Override
            protected Void call() {
                controlador.aceptarCondiciones(aceptadas);
                return null;
            }
        };
        guardado.setOnSucceeded(e -> navegacion.mostrarPrincipal());
        guardado.setOnFailed(e -> {
            botonAceptar.disableProperty().bind(casillaAcepto.selectedProperty().not());
            Throwable error = guardado.getException();
            if (error instanceof ReglaNegocioException) {
                mostrarError(error.getMessage());
            } else if (error instanceof PersistenciaException) {
                LOG.log(Level.WARNING, "No se pudo guardar el consentimiento", error);
                mostrarError(VistaLogin.SIN_CONEXION);
            } else {
                LOG.log(Level.SEVERE, "Error inesperado al guardar el consentimiento", error);
                mostrarError(VistaLogin.ERROR_INESPERADO);
            }
        });

        Thread hilo = new Thread(guardado, "consentimiento");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** CU-41 2a: no acepta, así que sale sin guardar nada y vuelve al inicio de sesión. */
    @FXML
    private void rechazar() {
        controlador.cerrarSesion();
        navegacion.mostrarLogin(RECHAZADAS);
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }
}
