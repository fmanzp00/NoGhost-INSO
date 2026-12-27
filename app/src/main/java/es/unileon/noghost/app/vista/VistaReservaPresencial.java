package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorReservaPresencial;
import es.unileon.noghost.control.FichaCliente;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.ClienteBloqueadoException;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Controlador de la vista {@code reserva-presencial.fxml} (RF-42, CU-42): el empleado busca al
 * cliente por su teléfono, lo da de alta si es nuevo, elige servicio, profesional, día y hora, y
 * confirma. Si el cliente tiene 3 o más inasistencias, una alerta modal lo impide.
 *
 * <p>Todo lo que consulta la base de datos va en un hilo aparte para no congelar la ventana.
 */
public class VistaReservaPresencial {

    private static final Logger LOG = Logger.getLogger(VistaReservaPresencial.class.getName());
    private static final NumberFormat EUROS = NumberFormat.getCurrencyInstance(Locale.of("es", "ES"));
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.of("es", "ES"));

    @FXML
    private VBox raiz;
    @FXML
    private RadioButton opcionPresencial;
    @FXML
    private RadioButton opcionTelefono;
    @FXML
    private TextField campoTelefono;
    @FXML
    private Button botonBuscar;
    @FXML
    private Label etiquetaCliente;
    @FXML
    private VBox panelAlta;
    @FXML
    private TextField campoNombre;
    @FXML
    private TextField campoApellidos;
    @FXML
    private CheckBox casillaConsentimiento;
    @FXML
    private Button botonAlta;
    @FXML
    private GridPane panelReserva;
    @FXML
    private ComboBox<Servicio> comboServicio;
    @FXML
    private ComboBox<Empleado> comboProfesional;
    @FXML
    private DatePicker selectorFecha;
    @FXML
    private Button botonHoras;
    @FXML
    private ListView<FranjaHoraria> listaHuecos;
    @FXML
    private Label etiquetaResumen;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonConfirmar;

    private final ControladorReservaPresencial controlador = new ControladorReservaPresencial();
    private Stage ventana;
    private Cliente cliente;

    void setVentana(Stage ventana) {
        this.ventana = ventana;
        ventana.setOnCloseRequest(e -> controlador.cancelar());
    }

    @FXML
    private void initialize() {
        comboServicio.setCellFactory(l -> celda(VistaReservaPresencial::textoServicio));
        comboServicio.setButtonCell(celda(VistaReservaPresencial::textoServicio));
        comboProfesional.setCellFactory(l -> celda(Empleado::getNombreCompleto));
        comboProfesional.setButtonCell(celda(Empleado::getNombreCompleto));
        listaHuecos.setCellFactory(l -> celda(f -> f.horaInicio().format(HORA) + " – "
                + f.horaFin().format(HORA)));
        listaHuecos.setPlaceholder(new Label("Elige servicio, profesional y fecha"));
        selectorFecha.setValue(LocalDate.now());
        selectorFecha.setDayCellFactory(d -> new DateCell() {
            @Override
            public void updateItem(LocalDate fecha, boolean vacia) {
                super.updateItem(fecha, vacia);
                setDisable(vacia || fecha.isBefore(LocalDate.now()));
            }
        });

        comboServicio.valueProperty().addListener((o, a, n) -> olvidarHuecos());
        comboProfesional.valueProperty().addListener((o, a, n) -> olvidarHuecos());
        selectorFecha.valueProperty().addListener((o, a, n) -> olvidarHuecos());
        listaHuecos.getSelectionModel().selectedItemProperty()
                .addListener((o, a, franja) -> elegirHora(franja));
        campoTelefono.textProperty().addListener((o, a, n) -> olvidarCliente());

        visible(panelAlta, false);
        panelReserva.setDisable(true);
        botonConfirmar.setDisable(true);
        etiquetaCliente.setText("");
        etiquetaResumen.setText("");
        mostrarError(null);
        Platform.runLater(campoTelefono::requestFocus);
    }

    /** CU-42 pasos 2-3. */
    @FXML
    private void buscar() {
        olvidarCliente();
        String telefono = campoTelefono.getText();
        enSegundoPlano(() -> controlador.buscarCliente(telefono), encontrado -> {
            if (encontrado.isPresent()) {
                empezarReserva(encontrado.get());
            } else {
                etiquetaCliente.setText("Cliente nuevo");
                visible(panelAlta, true);
                Platform.runLater(campoNombre::requestFocus);
            }
        });
    }

    /** CU-42 3a. */
    @FXML
    private void darDeAlta() {
        String nombre = campoNombre.getText();
        String apellidos = campoApellidos.getText();
        String telefono = campoTelefono.getText();
        Canal canal = canal();
        boolean consiente = casillaConsentimiento.isSelected();
        enSegundoPlano(() -> controlador.darDeAlta(nombre, apellidos, telefono, canal, consiente),
                ficha -> {
                    visible(panelAlta, false);
                    empezarReserva(ficha);
                });
    }

    /** CU-42 paso 4: comprueba las inasistencias y, si puede reservar, carga los desplegables. */
    private void empezarReserva(FichaCliente ficha) {
        Canal canal = canal();
        etiquetaCliente.setText(textoFicha(ficha));
        enSegundoPlano(() -> {
            controlador.iniciarReserva(ficha, canal);
            return new Opciones(controlador.listarServicios(), controlador.listarProfesionales());
        }, opciones -> {
            cliente = ficha.cliente();
            comboServicio.getItems().setAll(opciones.servicios());
            comboProfesional.getItems().setAll(opciones.profesionales());
            if (!opciones.servicios().isEmpty()) {
                comboServicio.getSelectionModel().selectFirst();
            }
            if (!opciones.profesionales().isEmpty()) {
                comboProfesional.getSelectionModel().selectFirst();
            }
            panelReserva.setDisable(false);
            opcionPresencial.setDisable(true);
            opcionTelefono.setDisable(true);
        });
    }

    /** CU-42 paso 6 (CU-29). */
    @FXML
    private void verHoras() {
        Servicio servicio = comboServicio.getValue();
        Empleado profesional = comboProfesional.getValue();
        LocalDate fecha = selectorFecha.getValue();
        if (servicio == null || profesional == null || fecha == null) {
            mostrarError("Elige el servicio, el profesional y la fecha.");
            return;
        }
        enSegundoPlano(() -> {
            controlador.seleccionarServicio(servicio.id());
            return controlador.seleccionarDia(fecha, profesional.getId());
        }, huecos -> {
            listaHuecos.getItems().setAll(huecos);
            if (huecos.isEmpty()) {
                mostrarError("No hay horas libres ese día con ese profesional. Prueba otra fecha.");
            }
        });
    }

    /** CU-42 paso 7: resumen. Elegir la hora no consulta la base de datos. */
    private void elegirHora(FranjaHoraria franja) {
        botonConfirmar.setDisable(franja == null);
        etiquetaResumen.setText("");
        if (franja == null) {
            return;
        }
        try {
            controlador.seleccionarHora(franja);
            etiquetaResumen.setText("Resumen: " + textoServicio(comboServicio.getValue())
                    + " con " + comboProfesional.getValue().getNombreCompleto() + ", el "
                    + franja.fecha().format(FECHA) + " a las " + franja.horaInicio().format(HORA)
                    + ". Importe: " + EUROS.format(controlador.calcularPrecio().cantidad()) + ".");
            mostrarError(null);
        } catch (ReglaNegocioException e) {
            botonConfirmar.setDisable(true);
            mostrarError(e.getMessage());
        }
    }

    /** CU-42 pasos 8-10. */
    @FXML
    private void confirmar() {
        enSegundoPlano(controlador::confirmar, cita -> {
            Alert aviso = new Alert(Alert.AlertType.INFORMATION, textoCita(cita));
            aviso.initOwner(ventana);
            aviso.setTitle("Reserva registrada");
            aviso.setHeaderText("Reserva registrada para " + cita.getCliente().getNombreCompleto());
            aviso.showAndWait();
            ventana.close();
        });
    }

    /** CU-42 *a: no se guarda ninguna cita. */
    @FXML
    private void cancelar() {
        controlador.cancelar();
        ventana.close();
    }

    private void olvidarCliente() {
        if (cliente != null) {
            controlador.cancelar();
        }
        cliente = null;
        etiquetaCliente.setText("");
        visible(panelAlta, false);
        panelReserva.setDisable(true);
        opcionPresencial.setDisable(false);
        opcionTelefono.setDisable(false);
        olvidarHuecos();
    }

    private void olvidarHuecos() {
        listaHuecos.getItems().clear();
        etiquetaResumen.setText("");
        botonConfirmar.setDisable(true);
    }

    private Canal canal() {
        return opcionTelefono.isSelected() ? Canal.TELEFONICA : Canal.PRESENCIAL;
    }

    /** Hace {@code trabajo} en otro hilo y, si va bien, {@code siVaBien} en el de la ventana. */
    private <T> void enSegundoPlano(Callable<T> trabajo, Consumer<T> siVaBien) {
        raiz.setDisable(true);
        mostrarError(null);
        Task<T> tarea = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabajo.call();
            }
        };
        tarea.setOnSucceeded(e -> {
            raiz.setDisable(false);
            siVaBien.accept(tarea.getValue());
        });
        tarea.setOnFailed(e -> {
            raiz.setDisable(false);
            mostrarFallo(tarea.getException());
        });
        Thread hilo = new Thread(tarea, "reserva-presencial");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void mostrarFallo(Throwable error) {
        if (error instanceof ClienteBloqueadoException bloqueo) {
            // CU-42 4a: alerta modal; el empleado no puede saltársela.
            Alert alerta = new Alert(Alert.AlertType.ERROR, bloqueo.getMessage());
            alerta.initOwner(ventana);
            alerta.setTitle("No se puede reservar");
            alerta.setHeaderText(bloqueo.getInasistencias() + " inasistencias");
            alerta.showAndWait();
            etiquetaCliente.setText(etiquetaCliente.getText() + " · bloqueado");
        } else if (error instanceof ReglaNegocioException) {
            mostrarError(error.getMessage());
            if (cliente != null && !listaHuecos.getItems().isEmpty()) {
                // CU-42 9a: el tramo se ha ocupado; se vuelven a pedir las horas.
                verHoras();
            }
        } else if (error instanceof PersistenciaException) {
            LOG.log(Level.WARNING, "Reserva presencial sin base de datos", error);
            mostrarError(VistaLogin.SIN_CONEXION);
        } else {
            LOG.log(Level.SEVERE, "Error inesperado en la reserva presencial", error);
            mostrarError(VistaLogin.ERROR_INESPERADO);
        }
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        visible(etiquetaError, mensaje != null);
    }

    private static void visible(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    private static String textoFicha(FichaCliente ficha) {
        Cliente c = ficha.cliente();
        String faltas = switch (ficha.inasistencias()) {
            case 0 -> "sin inasistencias";
            case 1 -> "1 inasistencia";
            default -> ficha.inasistencias() + " inasistencias";
        };
        return c.getNombreCompleto() + " · " + c.getTelefono() + " · " + faltas;
    }

    private static String textoServicio(Servicio s) {
        return s.nombre() + " (" + s.duracionMin() + " min, " + EUROS.format(s.precio()) + ")";
    }

    private static String textoCita(Cita cita) {
        FranjaHoraria f = cita.getFranja();
        return cita.getServicio().nombre() + " con " + cita.getProfesional().getNombreCompleto()
                + ", el " + f.fecha().format(FECHA) + " a las " + f.horaInicio().format(HORA)
                + ".\nCódigo de la cita: " + cita.getCodigo();
    }

    private static <T> ListCell<T> celda(Function<T, String> texto) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T valor, boolean vacia) {
                super.updateItem(valor, vacia);
                setText(vacia || valor == null ? null : texto.apply(valor));
            }
        };
    }

    /** Lo que se carga al abrir la reserva. */
    private record Opciones(List<Servicio> servicios, List<Empleado> profesionales) {
    }
}
