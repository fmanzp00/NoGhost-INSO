package es.unileon.noghost.app.controlador;

import es.unileon.noghost.app.vista.ManejadorErrores;
import es.unileon.noghost.control.ControladorNegocio;
import es.unileon.noghost.negocio.Servicio;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Controlador de la vista {@code servicios.fxml}: muestra el catálogo de servicios (activos e
 * inactivos) y abre el alta (RF-08, CU-08).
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
    private TableColumn<Servicio, String> columnaDescripcion;
    @FXML
    private TableColumn<Servicio, String> columnaDuracion;
    @FXML
    private TableColumn<Servicio, String> columnaPrecio;
    @FXML
    private TableColumn<Servicio, String> columnaEstado;
    @FXML
    private Label etiquetaEstado;
    @FXML
    private Button botonRecargar;

    private final ControladorNegocio controladorNegocio = new ControladorNegocio();

    @FXML
    private void initialize() {
        columnaNombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombre()));
        columnaDescripcion.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().descripcion().replaceAll("\\R", " ")));
        columnaDuracion.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().duracionMin() + " min"));
        columnaPrecio.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(formatearPrecio(c.getValue().precio())));
        columnaEstado.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().activo() ? "Activo" : "Inactivo"));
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
                return controladorNegocio.abrirCatalogo();
            }
        };
        consulta.setOnSucceeded(e -> {
            List<Servicio> servicios = consulta.getValue();
            tablaServicios.getItems().setAll(servicios);
            etiquetaEstado.setText(resumir(servicios));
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

    /** Abre el formulario de alta en una ventana modal; al guardar se recarga el listado. */
    @FXML
    private void abrirAltaServicio() {
        FXMLLoader cargador = new FXMLLoader(ServiciosControlador.class.getResource(
                "/es/unileon/noghost/app/vista/alta-servicio.fxml"));
        Parent raiz;
        try {
            raiz = cargador.load();
        } catch (IOException e) {
            // Lo recoge el manejador global de errores.
            throw new UncheckedIOException("No se pudo cargar alta-servicio.fxml", e);
        }
        AltaServicioControlador alta = cargador.getController();
        alta.setControladorNegocio(controladorNegocio);
        alta.setAlGuardar(this::cargarServicios);

        Stage ventana = new Stage();
        ventana.initModality(Modality.APPLICATION_MODAL);
        ventana.initOwner(tablaServicios.getScene().getWindow());
        ventana.setTitle("NoGhost · Nuevo servicio");
        ventana.setScene(new Scene(raiz));
        ventana.setResizable(false);
        ventana.show();
    }

    private static String resumir(List<Servicio> servicios) {
        long activos = servicios.stream().filter(Servicio::activo).count();
        String total = servicios.size() == 1 ? "1 servicio" : servicios.size() + " servicios";
        return total + " (" + activos + (activos == 1 ? " activo)" : " activos)");
    }

    private static String formatearPrecio(BigDecimal precio) {
        return FORMATO_EUROS.format(precio);
    }
}
