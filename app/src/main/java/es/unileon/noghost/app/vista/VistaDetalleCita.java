package es.unileon.noghost.app.vista;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorCitasImpl;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.control.DetalleCita;
import es.unileon.noghost.reservas.Cita;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Controlador de {@code detalle-cita.fxml}: muestra la ficha completa de una cita, la penalización
 * asociada si existe y permite cancelarla tras confirmar las condiciones Anti-Ghosting (RF-04, CU-04).
 */
public class VistaDetalleCita {

    private static final Logger LOG = Logger.getLogger(VistaDetalleCita.class.getName());
    private static final Locale ESPANOL = Locale.of("es", "ES");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("HH:mm", ESPANOL);

    @FXML
    private Label etiquetaCodigo;
    @FXML
    private Label etiquetaEstado;
    @FXML
    private Label etiquetaServicio;
    @FXML
    private Label etiquetaProfesional;
    @FXML
    private Label etiquetaFechaHora;
    @FXML
    private Label etiquetaCanal;
    @FXML
    private Label etiquetaPrecio;
    @FXML
    private Label etiquetaPenalizacion;
    @FXML
    private Label etiquetaAvisoPolitica;
    @FXML
    private Label etiquetaError;
    @FXML
    private Button botonModificarCita;
    @FXML
    private Button botonCancelarCita;
    @FXML
    private Button botonCerrar;

    private ControladorCitasImpl controlador;
    private DetalleCita detalleActual;
    private Consumer<String> alActualizar;

    /** Carga y muestra el detalle actualizado de la cita indicada. */
    void mostrar(long idCita, ControladorCitasImpl controlador, Consumer<String> alActualizar) {
        this.controlador = Objects.requireNonNull(controlador, "controlador");
        this.alActualizar = Objects.requireNonNull(alActualizar, "alActualizar");
        cargarDetalle(idCita);
    }

    @FXML
    private void modificarCita() {
        if (detalleActual == null || !detalleActual.cita().permiteModificar()) {
            return;
        }
        URL recurso = VistaDetalleCita.class.getResource("modificar-cita.fxml");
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
        vista.preparar(detalleActual.cita(), new ControladorReservas(), modificada -> {
            cerrar();
            alActualizar.accept("Cita " + modificada.getCodigo() + " modificada correctamente.");
        });

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.initOwner(botonCerrar.getScene().getWindow());
        modal.setTitle("NoGhost · Modificar cita");
        modal.setScene(new Scene(raiz));
        modal.setResizable(false);
        modal.show();
    }

    @FXML
    private void cancelarCita() {
        if (detalleActual == null || !detalleActual.cita().permiteCancelar()) {
            return;
        }
        if (!pedirConfirmacionCancelacion(detalleActual)) {
            return;
        }
        mostrarError(null);
        ocupado(true);

        long idCita = detalleActual.cita().getId();
        String codigo = detalleActual.cita().getCodigo();
        Task<Optional<Penalizacion>> cancelacion = new Task<>() {
            @Override
            protected Optional<Penalizacion> call() {
                return controlador.confirmarCancelacion(idCita, false, null);
            }
        };
        cancelacion.setOnSucceeded(e -> {
            Optional<Penalizacion> penalizacion = cancelacion.getValue();
            String mensaje = penalizacion
                    .map(p -> "Cita " + codigo + " cancelada con penalización de "
                            + p.getImporteDinero() + " (" + p.getPorcentaje() + ").")
                    .orElse("Cita " + codigo + " cancelada sin coste.");
            cerrar();
            alActualizar.accept(mensaje);
        });
        cancelacion.setOnFailed(e -> {
            ocupado(false);
            tratarError("cancelar la cita", cancelacion.getException());
        });
        lanzar(cancelacion, "cancelar-cita");
    }

    @FXML
    private void cerrar() {
        botonCerrar.getScene().getWindow().hide();
    }

    private void cargarDetalle(long idCita) {
        mostrarError(null);
        botonModificarCita.setDisable(true);
        botonCancelarCita.setDisable(true);
        etiquetaEstado.setText("Cargando…");

        Task<DetalleCita> consulta = new Task<>() {
            @Override
            protected DetalleCita call() {
                return controlador.consultarDetalle(idCita);
            }
        };
        consulta.setOnSucceeded(e -> rellenar(consulta.getValue()));
        consulta.setOnFailed(e -> {
            etiquetaEstado.setText("Error");
            tratarError("consultar el detalle de la cita", consulta.getException());
        });
        lanzar(consulta, "detalle-cita");
    }

    private void rellenar(DetalleCita detalle) {
        this.detalleActual = detalle;
        Cita cita = detalle.cita();
        etiquetaCodigo.setText(cita.getCodigo());
        etiquetaEstado.setText(cita.getEstado().getNombre());
        etiquetaServicio.setText(cita.getServicio().nombre() + " (" + cita.getServicio().duracionMin() + " min)");
        etiquetaProfesional.setText(cita.getProfesional().getNombreCompleto());
        etiquetaFechaHora.setText(
                FORMATO_FECHA.format(cita.getFranja().fecha()) + " de "
                + FORMATO_HORA.format(cita.getFranja().horaInicio()) + " a "
                + FORMATO_HORA.format(cita.getFranja().horaFin()));
        etiquetaCanal.setText(cita.getCanal().name());
        etiquetaPrecio.setText(cita.getPrecioAplicado().toString());
        etiquetaPenalizacion.setText(detalle.penalizacion()
                .map(p -> p.getImporteDinero() + " (" + p.getPorcentaje() + " · "
                        + p.getEstado().getDescripcion() + ")")
                .orElse("Sin penalización"));

        boolean cancelable = cita.permiteCancelar();
        botonModificarCita.setDisable(!cita.permiteModificar());
        botonCancelarCita.setDisable(!cancelable);
        if (cancelable) {
            String textoPolitica = detalle.costeSiCancela().esPositivo()
                    ? "Si cancelas ahora (menos de 24 h) se aplicará una penalización del "
                            + detalle.porcentajeSiCancela() + ": " + detalle.costeSiCancela() + "."
                    : "Cancelar ahora es gratuito (quedan 24 h o más hasta el inicio de la cita).";
            etiquetaAvisoPolitica.setText(textoPolitica);
            etiquetaAvisoPolitica.setVisible(true);
            etiquetaAvisoPolitica.setManaged(true);
        } else {
            etiquetaAvisoPolitica.setVisible(false);
            etiquetaAvisoPolitica.setManaged(false);
        }
    }

    private boolean pedirConfirmacionCancelacion(DetalleCita detalle) {
        ButtonType mantener = new ButtonType("No, mantener cita", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType confirmar = new ButtonType("Sí, cancelar cita", ButtonBar.ButtonData.OK_DONE);

        Alert dialogo = new Alert(Alert.AlertType.CONFIRMATION);
        dialogo.initOwner(botonCerrar.getScene().getWindow());
        dialogo.setTitle("Confirmar cancelación");
        dialogo.setHeaderText("¿Seguro que quieres cancelar la cita " + detalle.cita().getCodigo() + "?");
        if (detalle.costeSiCancela().esPositivo()) {
            dialogo.setContentText("Faltan menos de 24 horas para el inicio. Cancelar conlleva un recargo del "
                    + detalle.porcentajeSiCancela() + " (" + detalle.costeSiCancela()
                    + ") que quedará pendiente en tu cuenta.");
        } else {
            dialogo.setContentText("Quedan 24 horas o más para el inicio. La cancelación no tiene coste (0 €).");
        }
        dialogo.getButtonTypes().setAll(mantener, confirmar);
        Button botonMantener = (Button) dialogo.getDialogPane().lookupButton(mantener);
        if (botonMantener != null) {
            botonMantener.setDefaultButton(true);
        }
        Button botonConfirmar = (Button) dialogo.getDialogPane().lookupButton(confirmar);
        if (botonConfirmar != null) {
            botonConfirmar.setDefaultButton(false);
        }
        return dialogo.showAndWait().orElse(mantener) == confirmar;
    }

    private void ocupado(boolean ocupado) {
        botonModificarCita.setDisable(ocupado || detalleActual == null || !detalleActual.cita().permiteModificar());
        botonCancelarCita.setDisable(ocupado || detalleActual == null || !detalleActual.cita().permiteCancelar());
        botonCancelarCita.setText(ocupado ? "Cancelando…" : "Cancelar cita");
        botonCerrar.setDisable(ocupado);
    }

    private void mostrarError(String mensaje) {
        etiquetaError.setText(mensaje == null ? "" : mensaje);
        etiquetaError.setVisible(mensaje != null);
        etiquetaError.setManaged(mensaje != null);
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

    private static void lanzar(Task<?> tarea, String nombreHilo) {
        Thread hilo = new Thread(tarea, nombreHilo);
        hilo.setDaemon(true);
        hilo.start();
    }
}
