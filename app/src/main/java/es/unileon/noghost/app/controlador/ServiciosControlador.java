package es.unileon.noghost.app.controlador;

import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.ServicioDAO;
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
 * no responde, se muestra un aviso en la propia ventana en lugar de cerrarse.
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

    private final ServicioDAO servicioDAO = new ServicioDAO();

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
        etiquetaEstado.setText("Cargando servicios desde " + servicioDAO.destino() + "…");

        Task<List<Servicio>> consulta = new Task<>() {
            @Override
            protected List<Servicio> call() throws Exception {
                return servicioDAO.listarActivos();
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
            etiquetaEstado.setText("No se puede conectar con la base de datos ("
                    + servicioDAO.destino() + "). Levántala con «docker compose up -d db», "
                    + "revisa el .env y pulsa Recargar.\nDetalle: "
                    + consulta.getException().getMessage());
            botonRecargar.setDisable(false);
        });

        Thread hilo = new Thread(consulta, "carga-servicios");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static String formatearPrecio(BigDecimal precio) {
        return FORMATO_EUROS.format(precio);
    }
}
