package es.unileon.noghost.app.vista;

import es.unileon.noghost.control.ControladorAcceso;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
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

    @FXML
    private BorderPane raiz;
    @FXML
    private Label etiquetaUsuario;
    @FXML
    private Button botonReservaPresencial;

    static final String PERMISO_RESERVA_LOCAL = "RESERVA_PRESENCIAL";

    private final ControladorAcceso controlador = new ControladorAcceso();
    private Navegacion navegacion;

    void mostrar(Navegacion navegacion, Parent contenido) {
        this.navegacion = navegacion;
        Usuario usuario = SesionUsuario.getInstancia().getUsuario();
        etiquetaUsuario.setText(usuario.getNombreCompleto() + " · " + nombreRol(usuario));
        // RF-42: solo el personal con el permiso ve el botón (RBAC).
        boolean reservaLocal = SesionUsuario.getInstancia().tienePermiso(PERMISO_RESERVA_LOCAL);
        botonReservaPresencial.setVisible(reservaLocal);
        botonReservaPresencial.setManaged(reservaLocal);
        raiz.setCenter(contenido);
    }

    /** RF-42, CU-42: reserva para un cliente que está en el local o ha llamado. */
    @FXML
    private void nuevaReservaPresencial() {
        navegacion.abrirReservaPresencial();
    }

    @FXML
    private void cerrarSesion() {
        controlador.cerrarSesion();
        navegacion.mostrarLogin();
    }

    private static String nombreRol(Usuario usuario) {
        return switch (usuario.getRol()) {
            case ADMINISTRADOR -> "Administrador";
            case EMPLEADO -> "Empleado";
            case CLIENTE -> "Cliente";
        };
    }
}
