package es.unileon.noghost.app.controlador;

import es.unileon.noghost.negocio.Servicio;
import java.text.NumberFormat;
import java.util.Locale;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/**
 * Controlador de la vista {@code detalle-servicio.fxml}: muestra un servicio en solo lectura
 * (RF-08, CU-08).
 */
public class DetalleServicioControlador {

    @FXML
    private Label etiquetaNombre;
    @FXML
    private Label etiquetaDescripcion;
    @FXML
    private Label etiquetaPrecio;
    @FXML
    private Label etiquetaDuracion;
    @FXML
    private Label etiquetaEstado;
    @FXML
    private Button botonCerrar;

    /** Rellena la vista con los datos del servicio. */
    public void mostrar(Servicio s) {
        etiquetaNombre.setText(s.nombre());
        etiquetaDescripcion.setText(s.descripcion().isEmpty() ? "—" : s.descripcion());
        etiquetaPrecio.setText(
                NumberFormat.getCurrencyInstance(Locale.of("es", "ES")).format(s.precio()));
        etiquetaDuracion.setText(s.duracionMin() + " min");
        etiquetaEstado.setText(s.activo() ? "Activo" : "Inactivo");
    }

    @FXML
    private void cerrar() {
        botonCerrar.getScene().getWindow().hide();
    }
}
