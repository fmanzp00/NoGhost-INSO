package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorAcceso;
import es.unileon.noghost.control.ControladorRegistro;
import es.unileon.noghost.control.SolicitudRegistro;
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
 *
 * <p>También se usa en el alta de un cliente nuevo (CU-06 paso 5): entonces, al aceptar se guarda
 * la cuenta con su consentimiento, y si no acepta no se guarda nada (CU-06 5a).
 */
public class VistaPrivacidad {

    private static final Logger LOG = Logger.getLogger(VistaPrivacidad.class.getName());

    static final String RECHAZADAS = "Sin aceptar las condiciones de privacidad no puedes usar "
            + "NoGhost. Puedes aceptarlas la próxima vez que entres.";
    static final String ALTA_CANCELADA = "No se ha creado la cuenta: sin aceptar las condiciones "
            + "de privacidad no podemos guardar tus datos.";

    @FXML
    private Label etiquetaCargo;
    @FXML
    private CheckBox casillaAcepto;
    @FXML
    private Button botonAceptar;
    @FXML
    private Label etiquetaError;

    private final ControladorAcceso controlador = new ControladorAcceso();
    /** Solo en el alta (CU-06); en el primer acceso de un cliente ya registrado son null. */
    private final ControladorRegistro registro;
    private final SolicitudRegistro solicitud;
    private Navegacion navegacion;

    /** Primer acceso de un cliente ya registrado (CU-41). FXMLLoader usa este constructor. */
    public VistaPrivacidad() {
        this(null, null);
    }

    /** Alta de un cliente nuevo (CU-06 paso 5). */
    VistaPrivacidad(ControladorRegistro registro, SolicitudRegistro solicitud) {
        this.registro = registro;
        this.solicitud = solicitud;
    }

    private boolean esAlta() {
        return solicitud != null;
    }

    void setNavegacion(Navegacion navegacion) {
        this.navegacion = navegacion;
    }

    @FXML
    private void initialize() {
        boolean cargo = esAlta() ? registro.incluyeCondicionesDeCargo()
                : controlador.incluyeCondicionesDeCargo();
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
                if (esAlta()) {
                    registro.registrar(solicitud);
                } else {
                    controlador.aceptarCondiciones(aceptadas);
                }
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

    /**
     * CU-41 2a: no acepta, así que sale sin guardar nada y vuelve al inicio de sesión. En el alta
     * (CU-06 5a) todavía no hay sesión ni nada guardado: solo se descartan los datos.
     */
    @FXML
    private void rechazar() {
        if (esAlta()) {
            navegacion.mostrarLogin(ALTA_CANCELADA);
        } else {
            controlador.cerrarSesion();
            navegacion.mostrarLogin(RECHAZADAS);
        }
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }
}
