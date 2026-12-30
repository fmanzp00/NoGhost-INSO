package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorAvisos;
import es.unileon.noghost.mensajeria.AvisoDelPanel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Controlador de la vista {@code avisos.fxml}: el panel de avisos del cliente (RF-22). Al
 * abrirlo, los avisos nuevos salen marcados y después quedan como vistos.
 */
public class VistaAvisos {

    private static final Logger LOG = Logger.getLogger(VistaAvisos.class.getName());
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    private ListView<AvisoDelPanel> listaAvisos;
    @FXML
    private Label etiquetaEstado;
    @FXML
    private Label etiquetaError;

    private final ControladorAvisos controlador = new ControladorAvisos();
    private Stage ventana;

    /**
     * Abre el panel en una ventana modal sobre la principal.
     *
     * @param alCerrar qué hacer al cerrarlo (por ejemplo, poner a cero el contador del botón)
     */
    static void abrir(Window duena, Runnable alCerrar) {
        FXMLLoader cargador = new FXMLLoader(VistaAvisos.class.getResource("avisos.fxml"));
        Parent raiz;
        try {
            raiz = cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se puede cargar avisos.fxml", e);
        }
        Stage dialogo = new Stage();
        dialogo.initOwner(duena);
        dialogo.initModality(Modality.WINDOW_MODAL);
        dialogo.setTitle("NoGhost · Mis avisos");
        dialogo.setScene(new Scene(raiz));
        dialogo.setOnHidden(e -> alCerrar.run());
        VistaAvisos vista = cargador.getController();
        vista.ventana = dialogo;
        vista.cargar();
        dialogo.show();
    }

    @FXML
    private void initialize() {
        listaAvisos.setPlaceholder(new Label("No tienes avisos."));
        listaAvisos.setCellFactory(lista -> new ListCell<>() {
            @Override
            protected void updateItem(AvisoDelPanel aviso, boolean vacio) {
                super.updateItem(aviso, vacio);
                if (vacio || aviso == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                String nuevo = aviso.mostradaEnPanel() ? "" : "NUEVO · ";
                setText(nuevo + aviso.fechaHora().format(FECHA) + "\n" + aviso.texto());
                setWrapText(true);
                setPrefWidth(0);
                setStyle(aviso.mostradaEnPanel() ? "" : "-fx-font-weight: bold;");
            }
        });
    }

    /** Lee los avisos en segundo plano y, cuando ya se ven, los marca como vistos. */
    private void cargar() {
        Task<List<AvisoDelPanel>> consulta = new Task<>() {
            @Override
            protected List<AvisoDelPanel> call() {
                List<AvisoDelPanel> avisos = controlador.misAvisos();
                controlador.marcarVistos();
                return avisos;
            }
        };
        consulta.setOnSucceeded(e -> {
            List<AvisoDelPanel> avisos = consulta.getValue();
            listaAvisos.getItems().setAll(avisos);
            long nuevos = avisos.stream().filter(a -> !a.mostradaEnPanel()).count();
            etiquetaEstado.setText(avisos.isEmpty() ? "No tienes avisos."
                    : avisos.size() + (avisos.size() == 1 ? " aviso" : " avisos") + ", "
                            + nuevos + (nuevos == 1 ? " nuevo." : " nuevos."));
        });
        consulta.setOnFailed(e -> {
            etiquetaEstado.setText("No se pudieron cargar los avisos.");
            Throwable causa = consulta.getException();
            if (causa instanceof ReglaNegocioException) {
                etiquetaError.setText(causa.getMessage());
            } else if (causa instanceof PersistenciaException) {
                etiquetaError.setText("No hay conexión con la base de datos. Inténtalo más tarde.");
            } else {
                etiquetaError.setText("Ha ocurrido un error inesperado.");
            }
            LOG.log(Level.WARNING, "No se pudo cargar el panel de avisos", causa);
        });
        Thread hilo = new Thread(consulta, "panel-avisos");
        hilo.setDaemon(true);
        hilo.start();
    }

    @FXML
    private void cerrar() {
        ventana.close();
    }
}
