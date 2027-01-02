package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Empleado;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.util.StringConverter;

/**
 * Controlador de {@code modificar-cita.fxml}: permite al cliente reprogramar profesional, fecha
 * y hora de una cita pendiente manteniendo el servicio y el precio (RF-35, CU-35).
 */
public class VistaModificarCita {

    private static final Logger LOG = Logger.getLogger(VistaModificarCita.class.getName());
    private static final Locale ESPANOL = Locale.of("es", "ES");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("HH:mm", ESPANOL);

    @FXML
    private Label etiquetaCodigo;
    @FXML
    private Label etiquetaServicio;
    @FXML
    private Label etiquetaCitaActual;
    @FXML
    private ComboBox<Empleado> selectorProfesional;
    @FXML
    private DatePicker selectorFecha;
    @FXML
    private FlowPane panelHuecos;
    @FXML
    private Label etiquetaResumen;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonGuardar;
    @FXML
    private Button botonCancelar;

    private final ToggleGroup grupoHuecos = new ToggleGroup();
    private ControladorReservas controlador;
    private Cita citaOriginal;
    private Consumer<Cita> alModificar;
    private FranjaHoraria franjaSeleccionada;
    private Task<List<FranjaHoraria>> consultaHuecosActual;
    private boolean cargandoDatos;

    @FXML
    private void initialize() {
        configurarComboProfesionales();
        configurarSelectorFecha();
        mostrarError(null);
        mostrarMensajeHuecos("Cargando disponibilidad…");
    }

    /** Prepara la ventana con la cita a modificar, el controlador y el callback de confirmación. */
    void preparar(Cita cita, ControladorReservas controlador, Consumer<Cita> alModificar) {
        this.citaOriginal = Objects.requireNonNull(cita, "cita");
        this.controlador = Objects.requireNonNull(controlador, "controlador");
        this.alModificar = Objects.requireNonNull(alModificar, "alModificar");

        etiquetaCodigo.setText(cita.getCodigo());
        etiquetaServicio.setText(cita.getServicio().nombre() + " · "
                + cita.getServicio().duracionMin() + " min · " + cita.getPrecioAplicado());
        etiquetaCitaActual.setText(
                cita.getProfesional().getNombreCompleto() + " · "
                + FORMATO_FECHA.format(cita.getFranja().fecha()) + " de "
                + FORMATO_HORA.format(cita.getFranja().horaInicio()) + " a "
                + FORMATO_HORA.format(cita.getFranja().horaFin()));
        cargarProfesionales();
    }

    @FXML
    private void actualizarDisponibilidad() {
        if (cargandoDatos || controlador == null || citaOriginal == null || citaOriginal.getId() == null) {
            return;
        }
        limpiarSeleccionFranja();
        mostrarError(null);

        Empleado profesional = selectorProfesional.getValue();
        LocalDate fecha = selectorFecha.getValue();
        if (profesional == null || fecha == null) {
            mostrarMensajeHuecos("Elige profesional y fecha para ver los huecos libres.");
            return;
        }

        mostrarMensajeHuecos("Buscando horas disponibles…");
        long idCita = citaOriginal.getId();
        long idProfesional = profesional.getId();
        Task<List<FranjaHoraria>> consulta = new Task<>() {
            @Override
            protected List<FranjaHoraria> call() {
                return controlador.huecosParaModificar(idCita, fecha, idProfesional);
            }
        };
        consultaHuecosActual = consulta;
        consulta.setOnSucceeded(e -> {
            if (consulta == consultaHuecosActual) {
                mostrarHuecos(consulta.getValue());
            }
        });
        consulta.setOnFailed(e -> {
            if (consulta == consultaHuecosActual) {
                mostrarMensajeHuecos("No se pudieron consultar los huecos disponibles.");
                tratarError("consultar disponibilidad para modificar", consulta.getException());
            }
        });
        lanzar(consulta, "huecos-modificar-cita");
    }

    @FXML
    private void guardarCambios() {
        Empleado profesional = selectorProfesional.getValue();
        if (profesional == null || franjaSeleccionada == null || controlador == null || citaOriginal == null) {
            return;
        }
        mostrarError(null);
        ocupado(true);

        long idCita = citaOriginal.getId();
        long idProfesional = profesional.getId();
        FranjaHoraria nuevaFranja = franjaSeleccionada;
        Task<Cita> guardado = new Task<>() {
            @Override
            protected Cita call() {
                return controlador.modificarCita(idCita, idProfesional, nuevaFranja);
            }
        };
        guardado.setOnSucceeded(e -> {
            Cita modificada = guardado.getValue();
            cerrar();
            alModificar.accept(modificada);
        });
        guardado.setOnFailed(e -> {
            ocupado(false);
            tratarError("modificar la cita", guardado.getException());
            if (guardado.getException() instanceof ReglaNegocioException) {
                actualizarDisponibilidad();
            }
        });
        lanzar(guardado, "guardar-modificacion-cita");
    }

    @FXML
    private void cancelar() {
        cerrar();
    }

    private void cargarProfesionales() {
        cargandoDatos = true;
        mostrarError(null);
        setControlesDeshabilitados(true);

        Task<List<Empleado>> carga = new Task<>() {
            @Override
            protected List<Empleado> call() {
                return controlador.listarProfesionalesActivos();
            }
        };
        carga.setOnSucceeded(e -> {
            List<Empleado> profesionales = carga.getValue();
            selectorProfesional.getItems().setAll(profesionales);
            selectorFecha.setValue(citaOriginal.getFranja().fecha());
            seleccionarProfesionalActual(profesionales);
            setControlesDeshabilitados(false);
            cargandoDatos = false;

            if (profesionales.isEmpty()) {
                mostrarError("No hay profesionales activos disponibles.");
            } else {
                actualizarDisponibilidad();
            }
        });
        carga.setOnFailed(e -> {
            cargandoDatos = false;
            setControlesDeshabilitados(false);
            mostrarMensajeHuecos("No se pudieron cargar los profesionales.");
            tratarError("cargar los profesionales", carga.getException());
        });
        lanzar(carga, "profesionales-modificar-cita");
    }

    private void seleccionarProfesionalActual(List<Empleado> profesionales) {
        Long idActual = citaOriginal.getProfesional().getId();
        for (Empleado empleado : profesionales) {
            if (Objects.equals(empleado.getId(), idActual)) {
                selectorProfesional.getSelectionModel().select(empleado);
                return;
            }
        }
        if (!profesionales.isEmpty()) {
            selectorProfesional.getSelectionModel().selectFirst();
        }
    }

    private void mostrarHuecos(List<FranjaHoraria> huecos) {
        panelHuecos.getChildren().clear();
        grupoHuecos.getToggles().clear();
        if (huecos.isEmpty()) {
            mostrarMensajeHuecos("No hay horas disponibles para este día. Prueba otra fecha o profesional.");
            return;
        }
        for (FranjaHoraria franja : huecos) {
            ToggleButton boton = new ToggleButton(FORMATO_HORA.format(franja.horaInicio()));
            boton.setToggleGroup(grupoHuecos);
            boton.setOnAction(e -> {
                if (boton.isSelected()) {
                    seleccionarFranja(franja);
                } else {
                    limpiarSeleccionFranja();
                }
            });
            panelHuecos.getChildren().add(boton);
        }
    }

    private void seleccionarFranja(FranjaHoraria franja) {
        franjaSeleccionada = franja;
        Empleado profesional = selectorProfesional.getValue();
        etiquetaResumen.setText(String.format(
                "Nueva cita: %s con %s · %s de %s a %s · %s",
                citaOriginal.getServicio().nombre(),
                profesional.getNombreCompleto(),
                FORMATO_FECHA.format(franja.fecha()),
                FORMATO_HORA.format(franja.horaInicio()),
                FORMATO_HORA.format(franja.horaFin()),
                citaOriginal.getPrecioAplicado()));
        botonGuardar.setDisable(false);
    }

    private void limpiarSeleccionFranja() {
        franjaSeleccionada = null;
        grupoHuecos.selectToggle(null);
        etiquetaResumen.setText("Selecciona un nuevo tramo horario para guardar el cambio.");
        botonGuardar.setDisable(true);
    }

    private void configurarComboProfesionales() {
        selectorProfesional.setCellFactory(lista -> crearCeldaProfesional());
        selectorProfesional.setButtonCell(crearCeldaProfesional());
    }

    private static ListCell<Empleado> crearCeldaProfesional() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Empleado item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getNombreCompleto());
            }
        };
    }

    private void configurarSelectorFecha() {
        selectorFecha.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate valor) {
                return valor == null ? "" : FORMATO_FECHA.format(valor);
            }

            @Override
            public LocalDate fromString(String texto) {
                return selectorFecha.getValue();
            }
        });
    }

    private void mostrarMensajeHuecos(String mensaje) {
        panelHuecos.getChildren().setAll(new Label(mensaje));
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }

    private void ocupado(boolean ocupado) {
        botonGuardar.setDisable(ocupado || franjaSeleccionada == null);
        botonGuardar.setText(ocupado ? "Guardando…" : "Guardar cambios");
        botonCancelar.setDisable(ocupado);
        setControlesDeshabilitados(ocupado);
    }

    private void setControlesDeshabilitados(boolean deshabilitado) {
        selectorProfesional.setDisable(deshabilitado);
        selectorFecha.setDisable(deshabilitado);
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

    private void cerrar() {
        botonCancelar.getScene().getWindow().hide();
    }

    private static void lanzar(Task<?> tarea, String nombreHilo) {
        Thread hilo = new Thread(tarea, nombreHilo);
        hilo.setDaemon(true);
        hilo.start();
    }
}
