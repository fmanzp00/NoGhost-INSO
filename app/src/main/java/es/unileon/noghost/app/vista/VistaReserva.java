package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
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
 * Controlador de la vista {@code reserva.fxml}: asistente paso a paso para que un cliente
 * reserve una cita (RF-43, CU-43).
 */
public class VistaReserva {

    private static final Logger LOG = Logger.getLogger(VistaReserva.class.getName());
    private static final Locale ESPANOL = Locale.of("es", "ES");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("HH:mm", ESPANOL);

    @FXML
    private ComboBox<Servicio> selectorServicio;
    @FXML
    private ComboBox<Empleado> selectorProfesional;
    @FXML
    private DatePicker selectorFecha;
    @FXML
    private FlowPane panelHuecos;
    @FXML
    private Label etiquetaResumen;
    @FXML
    private Label etiquetaAviso24h;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonConfirmar;
    @FXML
    private Button botonCancelar;

    private final ToggleGroup grupoHuecos = new ToggleGroup();
    private ControladorReservas controlador;
    private Cliente cliente;
    private Consumer<Cita> alConfirmar;
    private FranjaHoraria franjaSeleccionada;
    private Task<List<FranjaHoraria>> consultaHuecosActual;
    private boolean cargandoDatos;

    @FXML
    private void initialize() {
        configurarComboServicios();
        configurarComboProfesionales();
        configurarSelectorFecha();
        mostrarError(null);
        mostrarAviso24h(false);
        mostrarMensajeHuecos("Elige servicio, profesional y fecha para ver los huecos libres.");
    }

    /** Prepara la ventana con el cliente conectado, el controlador y el callback de confirmación. */
    void preparar(Cliente cliente, ControladorReservas controlador, Consumer<Cita> alConfirmar) {
        this.cliente = Objects.requireNonNull(cliente, "cliente");
        this.controlador = Objects.requireNonNull(controlador, "controlador");
        this.alConfirmar = Objects.requireNonNull(alConfirmar, "alConfirmar");
        cargarDatosIniciales();
    }

    @FXML
    private void actualizarDisponibilidad() {
        if (cargandoDatos || controlador == null) {
            return;
        }
        limpiarSeleccionFranja();
        mostrarError(null);

        Servicio servicio = selectorServicio.getValue();
        Empleado profesional = selectorProfesional.getValue();
        LocalDate fecha = selectorFecha.getValue();
        if (servicio == null || profesional == null || fecha == null) {
            mostrarMensajeHuecos("Elige servicio, profesional y fecha para ver los huecos libres.");
            return;
        }

        mostrarMensajeHuecos("Buscando horas disponibles…");
        Task<List<FranjaHoraria>> consulta = new Task<>() {
            @Override
            protected List<FranjaHoraria> call() {
                controlador.iniciarReserva(cliente, Canal.ESCRITORIO);
                controlador.seleccionarServicio(servicio.id());
                return controlador.seleccionarDia(fecha, profesional.getId());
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
                mostrarMensajeHuecos("No se pudieron consultar los huecos.");
                tratarError("consultar la disponibilidad", consulta.getException());
            }
        });
        lanzar(consulta, "consulta-huecos");
    }

    @FXML
    private void confirmar() {
        if (franjaSeleccionada == null || controlador == null) {
            return;
        }
        mostrarError(null);
        ocupado(true);

        FranjaHoraria franja = franjaSeleccionada;
        Task<Cita> guardado = new Task<>() {
            @Override
            protected Cita call() {
                controlador.seleccionarHora(franja);
                return controlador.confirmarReserva();
            }
        };
        guardado.setOnSucceeded(e -> {
            Cita creada = guardado.getValue();
            cerrar();
            alConfirmar.accept(creada);
        });
        guardado.setOnFailed(e -> {
            ocupado(false);
            tratarError("confirmar la reserva", guardado.getException());
            if (guardado.getException() instanceof ReglaNegocioException) {
                actualizarDisponibilidad();
            }
        });
        lanzar(guardado, "confirmar-reserva");
    }

    @FXML
    private void cancelar() {
        if (controlador != null) {
            controlador.descartarReservaEnCurso();
        }
        cerrar();
    }

    private void cargarDatosIniciales() {
        cargandoDatos = true;
        mostrarError(null);
        mostrarMensajeHuecos("Cargando servicios y profesionales…");
        setControlesDeshabilitados(true);

        Task<DatosIniciales> carga = new Task<>() {
            @Override
            protected DatosIniciales call() {
                List<Servicio> servicios = controlador.listarServiciosActivos();
                List<Empleado> profesionales = controlador.listarProfesionalesActivos();
                return new DatosIniciales(servicios, profesionales);
            }
        };
        carga.setOnSucceeded(e -> {
            DatosIniciales datos = carga.getValue();
            selectorServicio.getItems().setAll(datos.servicios());
            selectorProfesional.getItems().setAll(datos.profesionales());
            selectorFecha.setValue(LocalDate.now());
            setControlesDeshabilitados(false);
            cargandoDatos = false;

            if (datos.servicios().isEmpty()) {
                mostrarError("No hay servicios activos disponibles para reservar.");
            } else if (datos.profesionales().isEmpty()) {
                mostrarError("No hay profesionales activos disponibles para reservar.");
            } else {
                selectorServicio.getSelectionModel().selectFirst();
                selectorProfesional.getSelectionModel().selectFirst();
                actualizarDisponibilidad();
            }
        });
        carga.setOnFailed(e -> {
            cargandoDatos = false;
            setControlesDeshabilitados(false);
            mostrarMensajeHuecos("No se pudieron cargar los datos de reserva.");
            tratarError("cargar servicios y profesionales", carga.getException());
        });
        lanzar(carga, "carga-datos-reserva");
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
        Servicio servicio = selectorServicio.getValue();
        Empleado profesional = selectorProfesional.getValue();
        Dinero precio = Dinero.euros(servicio.precio());
        etiquetaResumen.setText(String.format(
                "%s con %s · %s de %s a %s · %s",
                servicio.nombre(),
                profesional.getNombreCompleto(),
                FORMATO_FECHA.format(franja.fecha()),
                FORMATO_HORA.format(franja.horaInicio()),
                FORMATO_HORA.format(franja.horaFin()),
                precio));
        mostrarAviso24h(controlador.faltaMenosDe24Horas(franja));
        botonConfirmar.setDisable(false);
    }

    private void limpiarSeleccionFranja() {
        franjaSeleccionada = null;
        grupoHuecos.selectToggle(null);
        etiquetaResumen.setText("Selecciona un tramo horario para ver el resumen.");
        mostrarAviso24h(false);
        botonConfirmar.setDisable(true);
    }

    private void configurarComboServicios() {
        selectorServicio.setCellFactory(lista -> crearCeldaServicio());
        selectorServicio.setButtonCell(crearCeldaServicio());
    }

    private static ListCell<Servicio> crearCeldaServicio() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Servicio item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.nombre() + " · " + item.duracionMin() + " min · "
                            + Dinero.euros(item.precio()));
                }
            }
        };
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

    private void mostrarAviso24h(boolean visible) {
        etiquetaAviso24h.setVisible(visible);
        etiquetaAviso24h.setManaged(visible);
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
    }

    private void ocupado(boolean ocupado) {
        botonConfirmar.setDisable(ocupado || franjaSeleccionada == null);
        botonConfirmar.setText(ocupado ? "Confirmando…" : "Confirmar reserva");
        botonCancelar.setDisable(ocupado);
        setControlesDeshabilitados(ocupado);
    }

    private void setControlesDeshabilitados(boolean deshabilitado) {
        selectorServicio.setDisable(deshabilitado);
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

    private record DatosIniciales(List<Servicio> servicios, List<Empleado> profesionales) {
    }
}
