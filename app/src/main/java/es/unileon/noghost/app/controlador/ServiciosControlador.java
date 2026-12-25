package es.unileon.noghost.app.controlador;

import es.unileon.noghost.app.vista.Dialogos;
import es.unileon.noghost.app.vista.ManejadorErrores;
import es.unileon.noghost.control.ControladorNegocio;
import es.unileon.noghost.negocio.Servicio;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.MouseButton;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Controlador de la vista {@code servicios.fxml}: muestra el catálogo de servicios (activos e
 * inactivos) y da acceso al alta, el detalle, la edición y la baja lógica (RF-08, CU-08).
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
    @FXML
    private Button botonDetalle;
    @FXML
    private Button botonEditar;
    @FXML
    private Button botonBaja;

    private final ControladorNegocio controladorNegocio = new ControladorNegocio();
    /** Hay una consulta o una baja del servicio elegido en marcha: evita repetirla. */
    private final BooleanProperty ocupado = new SimpleBooleanProperty();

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
        enlazarAcciones();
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

    @FXML
    private void abrirAltaServicio() {
        abrirFormulario("NoGhost · Nuevo servicio", null);
    }

    @FXML
    private void verDetalle() {
        conServicioActual(servicio -> this.<DetalleServicioControlador>abrirVentana(
                "detalle-servicio.fxml", "NoGhost · Detalle del servicio",
                detalle -> detalle.mostrar(servicio)));
    }

    @FXML
    private void editarServicio() {
        conServicioActual(servicio -> abrirFormulario("NoGhost · Editar servicio", servicio));
    }

    /** Pide confirmación y da de baja el servicio elegido (baja lógica). */
    @FXML
    private void darDeBaja() {
        Servicio elegido = tablaServicios.getSelectionModel().getSelectedItem();
        if (elegido == null || !Dialogos.confirmar(
                "Dar de baja «" + elegido.nombre() + "»",
                "El servicio no se borra: queda inactivo, deja de ofrecerse para nuevas "
                        + "reservas y las citas ya confirmadas se mantienen. "
                        + "¿Quieres darlo de baja?",
                "Dar de baja")) {
            return;
        }
        Task<Void> baja = new Task<>() {
            @Override
            protected Void call() {
                controladorNegocio.desactivarServicio(elegido);
                return null;
            }
        };
        baja.setOnSucceeded(e -> {
            ocupado.set(false);
            cargarServicios();
        });
        baja.setOnFailed(e -> {
            ocupado.set(false);
            ManejadorErrores.mostrar(baja.getException());
        });
        lanzar(baja, "baja-servicio");
    }

    /** Activa los botones según la fila elegida y abre el detalle con doble clic. */
    private void enlazarAcciones() {
        var seleccion = tablaServicios.getSelectionModel().selectedItemProperty();
        BooleanBinding sinSeleccion = seleccion.isNull().or(ocupado);
        botonDetalle.disableProperty().bind(sinSeleccion);
        botonEditar.disableProperty().bind(sinSeleccion);
        botonBaja.disableProperty().bind(sinSeleccion.or(Bindings.createBooleanBinding(
                () -> seleccion.get() != null && !seleccion.get().activo(), seleccion)));
        tablaServicios.setRowFactory(tabla -> {
            TableRow<Servicio> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2
                        && !fila.isEmpty()) {
                    verDetalle();
                }
            });
            return fila;
        });
    }

    /** Vuelve a leer el servicio elegido y, con sus datos actuales, ejecuta la acción. */
    private void conServicioActual(Consumer<Servicio> accion) {
        Servicio elegido = tablaServicios.getSelectionModel().getSelectedItem();
        if (elegido == null || ocupado.get()) {
            return;
        }
        Task<Servicio> consulta = new Task<>() {
            @Override
            protected Servicio call() {
                return controladorNegocio.obtenerServicio(elegido.id());
            }
        };
        consulta.setOnSucceeded(e -> {
            ocupado.set(false);
            accion.accept(consulta.getValue());
        });
        consulta.setOnFailed(e -> {
            ocupado.set(false);
            ManejadorErrores.mostrar(consulta.getException());
        });
        lanzar(consulta, "consulta-servicio");
    }

    private void lanzar(Task<?> tarea, String nombreHilo) {
        ocupado.set(true);
        Thread hilo = new Thread(tarea, nombreHilo);
        hilo.setDaemon(true);
        hilo.start();
    }

    /**
     * Abre el formulario en una ventana modal; al guardar se recarga el listado.
     *
     * @param servicio el que se edita, o {@code null} para un alta
     */
    private void abrirFormulario(String titulo, Servicio servicio) {
        this.<FormularioServicioControlador>abrirVentana(
                "formulario-servicio.fxml", titulo, formulario -> {
                    formulario.setControladorNegocio(controladorNegocio);
                    formulario.setAlGuardar(this::cargarServicios);
                    if (servicio != null) {
                        formulario.editar(servicio);
                    }
                });
    }

    /** Carga la vista, prepara su controlador y la muestra en una ventana modal. */
    private <T> void abrirVentana(String vista, String titulo, Consumer<T> preparar) {
        FXMLLoader cargador = new FXMLLoader(ServiciosControlador.class.getResource(
                "/es/unileon/noghost/app/vista/" + vista));
        Parent raiz;
        try {
            raiz = cargador.load();
        } catch (IOException e) {
            // Lo recoge el manejador global de errores.
            throw new UncheckedIOException("No se pudo cargar " + vista, e);
        }
        preparar.accept(cargador.getController());

        Stage ventana = new Stage();
        ventana.initModality(Modality.APPLICATION_MODAL);
        ventana.initOwner(tablaServicios.getScene().getWindow());
        ventana.setTitle(titulo);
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
