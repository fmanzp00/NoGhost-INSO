package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorCitasImpl;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.ReadOnlyStringWrapper;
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
 * Controlador de la vista {@code mis-citas.fxml}: muestra las citas del cliente autenticado y
 * permite abrir el asistente para reservar una nueva cita (RF-43, CU-43).
 */
public class VistaMisCitas {

    private static final Logger LOG = Logger.getLogger(VistaMisCitas.class.getName());
    private static final Locale ESPANOL = Locale.of("es", "ES");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("HH:mm", ESPANOL);

    @FXML
    private TableView<Cita> tablaCitas;
    @FXML
    private TableColumn<Cita, String> columnaCodigo;
    @FXML
    private TableColumn<Cita, String> columnaFechaHora;
    @FXML
    private TableColumn<Cita, String> columnaServicio;
    @FXML
    private TableColumn<Cita, String> columnaProfesional;
    @FXML
    private TableColumn<Cita, String> columnaPrecio;
    @FXML
    private TableColumn<Cita, String> columnaEstado;
    @FXML
    private Button botonNuevaReserva;
    @FXML
    private Button botonModificar;
    @FXML
    private Button botonDetalle;
    @FXML
    private Button botonRecargar;
    @FXML
    private Label etiquetaEstado;
    @FXML
    private Label etiquetaError;

    private final ControladorReservas controlador = new ControladorReservas();
    private Cliente clienteActual;

    @FXML
    private void initialize() {
        columnaCodigo.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCodigo()));
        columnaFechaHora.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatearFranja(c.getValue())));
        columnaServicio.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getServicio().nombre()));
        columnaProfesional.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().getProfesional().getNombreCompleto()));
        columnaPrecio.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().getPrecioAplicado().toString()));
        columnaEstado.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().getEstado().getNombre()));
        tablaCitas.setPlaceholder(new Label("Todavía no tienes citas registradas."));
        botonDetalle.disableProperty().bind(
                tablaCitas.getSelectionModel().selectedItemProperty().isNull());
        tablaCitas.getSelectionModel().selectedItemProperty().addListener((obs, anterior, nueva) ->
                botonModificar.setDisable(nueva == null || !nueva.permiteModificar()));
        tablaCitas.setRowFactory(tabla -> {
            TableRow<Cita> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !fila.isEmpty()) {
                    abrirDetalle();
                }
            });
            return fila;
        });

        Usuario usuario = SesionUsuario.getInstancia().getUsuario();
        if (usuario instanceof Cliente cliente) {
            this.clienteActual = cliente;
            cargarCitas();
        } else {
            botonNuevaReserva.setDisable(true);
            botonRecargar.setDisable(true);
            etiquetaEstado.setText("Esta pantalla solo está disponible para clientes.");
        }
    }

    @FXML
    private void cargarCitas() {
        cargarCitasConMensaje(null);
    }

    @FXML
    private void abrirModificar() {
        Cita seleccionada = tablaCitas.getSelectionModel().getSelectedItem();
        if (seleccionada == null || seleccionada.getId() == null || !seleccionada.permiteModificar()) {
            return;
        }
        URL recurso = VistaMisCitas.class.getResource("modificar-cita.fxml");
        if (recurso == null) {
            throw new IllegalStateException("No se encuentra la vista modificar-cita.fxml");
        }
        FXMLLoader cargador = new FXMLLoader(recurso);
        Parent raiz;
        try {
            raiz = cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar modificar-cita.fxml", e);
        }
        VistaModificarCita vista = cargador.getController();
        vista.preparar(seleccionada, new ControladorReservas(), modificada ->
                cargarCitasConMensaje("Cita " + modificada.getCodigo() + " modificada correctamente."));

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.initOwner(tablaCitas.getScene().getWindow());
        modal.setTitle("NoGhost · Modificar cita");
        modal.setScene(new Scene(raiz));
        modal.setResizable(false);
        modal.show();
    }

    @FXML
    private void abrirDetalle() {
        Cita seleccionada = tablaCitas.getSelectionModel().getSelectedItem();
        if (seleccionada == null || seleccionada.getId() == null) {
            return;
        }
        URL recurso = VistaMisCitas.class.getResource("detalle-cita.fxml");
        if (recurso == null) {
            throw new IllegalStateException("No se encuentra la vista detalle-cita.fxml");
        }
        FXMLLoader cargador = new FXMLLoader(recurso);
        Parent raiz;
        try {
            raiz = cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar detalle-cita.fxml", e);
        }
        VistaDetalleCita vista = cargador.getController();
        vista.mostrar(seleccionada.getId(), new ControladorCitasImpl(), this::cargarCitasConMensaje);

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.initOwner(tablaCitas.getScene().getWindow());
        modal.setTitle("NoGhost · Detalle de la cita");
        modal.setScene(new Scene(raiz));
        modal.setResizable(false);
        modal.show();
    }

    @FXML
    private void abrirNuevaReserva() {
        if (clienteActual == null) {
            return;
        }
        URL recurso = VistaMisCitas.class.getResource("reserva.fxml");
        if (recurso == null) {
            throw new IllegalStateException("No se encuentra la vista reserva.fxml");
        }
        FXMLLoader cargador = new FXMLLoader(recurso);
        Parent raiz;
        try {
            raiz = cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar reserva.fxml", e);
        }
        VistaReserva vista = cargador.getController();
        vista.preparar(clienteActual, new ControladorReservas(), creada ->
                cargarCitasConMensaje("Reserva confirmada con código " + creada.getCodigo() + "."));

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.initOwner(tablaCitas.getScene().getWindow());
        modal.setTitle("NoGhost · Nueva reserva");
        modal.setScene(new Scene(raiz));
        modal.setResizable(false);
        modal.show();
    }

    protected void cargarCitasConMensaje(String mensajeExito) {
        if (clienteActual == null) {
            return;
        }
        mostrarError(null);
        botonRecargar.setDisable(true);
        etiquetaEstado.setText("Cargando citas…");

        Cliente cliente = clienteActual;
        Task<List<Cita>> consulta = new Task<>() {
            @Override
            protected List<Cita> call() {
                return controlador.verMisCitas(cliente);
            }
        };
        consulta.setOnSucceeded(e -> {
            List<Cita> citas = consulta.getValue();
            tablaCitas.getItems().setAll(citas);
            String resumen = resumir(citas);
            etiquetaEstado.setText(mensajeExito == null ? resumen : mensajeExito + " · " + resumen);
            botonRecargar.setDisable(false);
        });
        consulta.setOnFailed(e -> {
            botonRecargar.setDisable(false);
            etiquetaEstado.setText("No se pudieron cargar las citas.");
            tratarError("cargar las citas del cliente", consulta.getException());
        });

        Thread hilo = new Thread(consulta, "carga-mis-citas");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void tratarError(String accion, Throwable error) {
        if (error instanceof ReglaNegocioException) {
            mostrarError(error.getMessage());
        } else if (error instanceof PersistenciaException) {
            LOG.log(Level.WARNING, "Error de base de datos al " + accion, error);
            mostrarError(VistaLogin.SIN_CONEXION);
        } else {
            LOG.log(Level.SEVERE, "Error inesperado al " + accion, error);
            mostrarError(VistaLogin.ERROR_INESPERADO);
        }
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }

    private static String formatearFranja(Cita cita) {
        return FORMATO_FECHA.format(cita.getFranja().fecha()) + " "
                + FORMATO_HORA.format(cita.getFranja().horaInicio()) + " - "
                + FORMATO_HORA.format(cita.getFranja().horaFin());
    }

    private static String resumir(List<Cita> citas) {
        if (citas.isEmpty()) {
            return "Sin citas registradas";
        }
        return citas.size() == 1 ? "1 cita" : citas.size() + " citas";
    }
}
