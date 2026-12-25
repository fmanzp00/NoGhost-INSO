package es.unileon.noghost.app.controlador;

import es.unileon.noghost.app.vista.ManejadorErrores;
import es.unileon.noghost.control.ControladorNegocio;
import es.unileon.noghost.negocio.Servicio;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Controlador de la vista {@code servicios.fxml}: lista los servicios activos.
 *
 * <p>La consulta se hace en un hilo aparte para no congelar la ventana. Si la base de datos
 * no responde, la ventana no se cierra: indica que no se han podido cargar los servicios y avisa
 * con el diálogo común, que ofrece reintentar. El detalle técnico solo va al log.
 */
public class ServiciosControlador {

    private static final String ESTILO_ERROR = "-fx-text-fill: #b3261e;";
    private static final NumberFormat FORMATO_EUROS =
            NumberFormat.getCurrencyInstance(Locale.of("es", "ES"));

    @FXML
    private TableView<Servicio> tablaServicios;
    @FXML
    private TableColumn<Servicio, String> columnaNombre;
    @FXML
    private TableColumn<Servicio, String> columnaDuracion;
    @FXML
    private TableColumn<Servicio, String> columnaPrecio;
    @FXML
    private Label etiquetaEstado;
    @FXML
    private Button botonRecargar;

    private final ControladorNegocio controladorNegocio = new ControladorNegocio();

    @FXML
    private void initialize() {
        columnaNombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombre()));
        columnaDuracion.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().duracionMin() + " min"));
        columnaPrecio.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(formatearPrecio(c.getValue().precio())));
        tablaServicios.setPlaceholder(new Label("No hay servicios que mostrar"));
        cargarServicios();
    }

    @FXML
    private void cargarServicios() {
        botonRecargar.setDisable(true);
        etiquetaEstado.setStyle("");
        etiquetaEstado.setText("Cargando servicios…");

        Task<List<Servicio>> consulta = new Task<>() {
            @Override
            protected List<Servicio> call() {
                return controladorNegocio.listarServiciosActivos();
            }
        };
        consulta.setOnSucceeded(e -> {
            List<Servicio> servicios = consulta.getValue();
            tablaServicios.getItems().setAll(servicios);
            etiquetaEstado.setText(servicios.size() + " servicios activos");
            botonRecargar.setDisable(false);
        });
        consulta.setOnFailed(e -> {
            tablaServicios.getItems().clear();
            etiquetaEstado.setStyle(ESTILO_ERROR);
            etiquetaEstado.setText("No se han podido cargar los servicios.");
            botonRecargar.setDisable(false);
            ManejadorErrores.mostrar(consulta.getException(), this::cargarServicios);
        });

        Thread hilo = new Thread(consulta, "carga-servicios");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static String formatearPrecio(BigDecimal precio) {
        return FORMATO_EUROS.format(precio);
    }
}
