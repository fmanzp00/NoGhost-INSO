package es.unileon.noghost.app.vista;

import es.unileon.noghost.control.ControladorAcceso;
import es.unileon.noghost.control.ControladorAvisos;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;

/**
 * Controlador de la vista {@code ventana-principal.fxml}: barra con el usuario de la sesión y el
 * botón «Cerrar sesión» (RF-44, CU-44), y debajo el contenido de la aplicación.
 */
public class VistaPrincipal {

    private static final Logger LOG = Logger.getLogger(VistaPrincipal.class.getName());

    @FXML
    private BorderPane raiz;
    @FXML
    private Label etiquetaUsuario;

    private final ControladorAcceso controlador = new ControladorAcceso();
    private Navegacion navegacion;

    /** RF-22: botón del panel de avisos, solo para clientes, con los avisos sin ver. */
    @FXML
    private Button botonAvisos;

    void mostrar(Navegacion navegacion, Parent contenido) {
        this.navegacion = navegacion;
        Usuario usuario = SesionUsuario.getInstancia().getUsuario();
        etiquetaUsuario.setText(usuario.getNombreCompleto() + " · " + nombreRol(usuario));
        raiz.setCenter(contenido);
        boolean esCliente = usuario instanceof Cliente;
        botonAvisos.setVisible(esCliente);
        botonAvisos.setManaged(esCliente);
        if (esCliente) {
            actualizarAvisos();
        }
    }

    @FXML
    private void cerrarSesion() {
        controlador.cerrarSesion();
        navegacion.mostrarLogin();
    }

    /** RF-22: abre el panel de avisos; al cerrarlo, el contador vuelve a contar. */
    @FXML
    private void abrirAvisos() {
        VistaAvisos.abrir(raiz.getScene().getWindow(), this::actualizarAvisos);
    }

    /** Cuenta en segundo plano los avisos sin ver: «Avisos (2)». */
    private void actualizarAvisos() {
        Task<Integer> cuenta = new Task<>() {
            @Override
            protected Integer call() {
                return new ControladorAvisos().sinVer();
            }
        };
        cuenta.setOnSucceeded(e -> botonAvisos.setText(
                cuenta.getValue() == 0 ? "Avisos" : "Avisos (" + cuenta.getValue() + ")"));
        cuenta.setOnFailed(e -> LOG.log(Level.WARNING, "No se pudieron contar los avisos",
                cuenta.getException()));
        Thread hilo = new Thread(cuenta, "contar-avisos");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static String nombreRol(Usuario usuario) {
        return switch (usuario.getRol()) {
            case ADMINISTRADOR -> "Administrador";
            case EMPLEADO -> "Empleado";
            case CLIENTE -> "Cliente";
        };
    }
}
