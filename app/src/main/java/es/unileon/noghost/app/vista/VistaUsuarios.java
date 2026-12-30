package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.AltaUsuario;
import es.unileon.noghost.control.DatosUsuario;
import es.unileon.noghost.control.FichaUsuario;
import es.unileon.noghost.control.OperacionesUsuarios;
import es.unileon.noghost.control.ProxyAdministracion;
import es.unileon.noghost.usuarios.Rol;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Controlador de la vista {@code usuarios.fxml} (RF-11, CU-11): el administrador busca, da de
 * alta, edita y da de baja usuarios, y les cambia el rol o el estado.
 *
 * <p>Solo conoce {@link OperacionesUsuarios}: recibe el {@link ProxyAdministracion}, que
 * comprueba el permiso antes de cada operación. Todo lo que va a la base de datos se hace en un
 * hilo aparte para no congelar la ventana.
 */
public class VistaUsuarios {

    private static final Logger LOG = Logger.getLogger(VistaUsuarios.class.getName());

    @FXML
    private VBox raiz;
    @FXML
    private TextField campoBuscar;
    @FXML
    private TableView<FichaUsuario> tablaUsuarios;
    @FXML
    private TableColumn<FichaUsuario, String> columnaNombre;
    @FXML
    private TableColumn<FichaUsuario, String> columnaTelefono;
    @FXML
    private TableColumn<FichaUsuario, String> columnaCorreo;
    @FXML
    private TableColumn<FichaUsuario, String> columnaRol;
    @FXML
    private TableColumn<FichaUsuario, String> columnaEstado;
    @FXML
    private Label etiquetaTotal;
    @FXML
    private Label etiquetaFormulario;
    @FXML
    private TextField campoNombre;
    @FXML
    private TextField campoApellidos;
    @FXML
    private TextField campoTelefono;
    @FXML
    private TextField campoCorreo;
    @FXML
    private ComboBox<Rol> comboRol;
    @FXML
    private ComboBox<EstadoCuenta> comboEstado;
    @FXML
    private Label etiquetaCorreo;
    @FXML
    private Label etiquetaError;
    @FXML
    private Label etiquetaInfo;
    @FXML
    private Button botonBaja;
    @FXML
    private Button botonGuardar;

    private final OperacionesUsuarios usuarios = new ProxyAdministracion();
    private Stage ventana;
    /** El usuario que se está editando, o {@code null} si es uno nuevo. */
    private FichaUsuario seleccionado;

    void setVentana(Stage ventana) {
        this.ventana = ventana;
    }

    @FXML
    private void initialize() {
        columnaNombre.setCellValueFactory(c -> texto(c.getValue().nombreCompleto()));
        columnaTelefono.setCellValueFactory(c -> texto(c.getValue().telefono()));
        columnaCorreo.setCellValueFactory(c -> texto(c.getValue().correo()));
        columnaRol.setCellValueFactory(c -> texto(nombreRol(c.getValue().rol())));
        columnaEstado.setCellValueFactory(c -> texto(nombreEstado(c.getValue().estado())));
        tablaUsuarios.setPlaceholder(new Label("No hay usuarios que coincidan"));
        tablaUsuarios.getSelectionModel().selectedItemProperty()
                .addListener((o, a, ficha) -> {
                    if (ficha != null) {
                        editar(ficha);
                    }
                });

        comboRol.setItems(FXCollections.observableArrayList(Rol.values()));
        comboRol.setCellFactory(l -> celda(VistaUsuarios::nombreRol));
        comboRol.setButtonCell(celda(VistaUsuarios::nombreRol));
        comboEstado.setItems(FXCollections.observableArrayList(
                EstadoCuenta.ACTIVA, EstadoCuenta.INACTIVA));
        comboEstado.setCellFactory(l -> celda(VistaUsuarios::nombreEstado));
        comboEstado.setButtonCell(celda(VistaUsuarios::nombreEstado));

        nuevo();
        buscar();
    }

    /** CU-11 paso 1: lista los usuarios (con el texto del buscador, si hay). */
    @FXML
    private void buscar() {
        String filtro = campoBuscar.getText();
        enSegundoPlano(() -> usuarios.listar(filtro), this::mostrarLista);
    }

    /** CU-11 paso 2: formulario vacío para dar de alta. */
    @FXML
    private void nuevo() {
        seleccionado = null;
        tablaUsuarios.getSelectionModel().clearSelection();
        etiquetaFormulario.setText("Nuevo usuario");
        campoNombre.clear();
        campoApellidos.clear();
        campoTelefono.clear();
        campoCorreo.clear();
        comboRol.setValue(Rol.EMPLEADO);
        comboEstado.setValue(EstadoCuenta.ACTIVA);
        comboEstado.setDisable(false);
        etiquetaCorreo.setText("Tendrá una contraseña provisional que verás al guardar.");
        botonBaja.setDisable(true);
        botonGuardar.setDisable(false);
        mostrarError(null);
        Platform.runLater(campoNombre::requestFocus);
    }

    /** CU-11 pasos 3-7: guarda el alta o los cambios. */
    @FXML
    private void guardar() {
        DatosUsuario datos = new DatosUsuario(campoNombre.getText(), campoApellidos.getText(),
                campoTelefono.getText(), campoCorreo.getText(), comboRol.getValue(),
                comboEstado.getValue());
        etiquetaInfo.setText("");
        if (seleccionado == null) {
            enSegundoPlano(() -> usuarios.crear(datos), this::alGuardarAlta);
        } else {
            long id = seleccionado.id();
            boolean reactiva = seleccionado.estado() == EstadoCuenta.BAJA;
            enSegundoPlano(() -> usuarios.editar(id, datos), ficha -> {
                etiquetaInfo.setText(reactiva
                        ? ficha.nombreCompleto() + " vuelve a estar dado de alta."
                        : "Cambios guardados.");
                recargarYSeleccionar(ficha.id());
            });
        }
    }

    /** RF-11: baja de la cuenta, con confirmación. No se borra: se conserva su historial. */
    @FXML
    private void darDeBaja() {
        if (seleccionado == null) {
            return;
        }
        ButtonType siBaja = new ButtonType("Dar de baja", ButtonBar.ButtonData.OK_DONE);
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "La cuenta de " + seleccionado.nombreCompleto() + " dejará de poder entrar. "
                + "Su historial (citas y cobros) se conserva.",
                siBaja, ButtonType.CANCEL);
        confirmacion.initOwner(ventana);
        confirmacion.setTitle("Dar de baja");
        confirmacion.setHeaderText("¿Dar de baja a " + seleccionado.nombreCompleto() + "?");
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != siBaja) {
            return;
        }
        long id = seleccionado.id();
        etiquetaInfo.setText("");
        enSegundoPlano(() -> usuarios.darDeBaja(id), ficha -> {
            etiquetaInfo.setText(ficha.nombreCompleto() + " está dado de baja.");
            recargarYSeleccionar(ficha.id());
        });
    }

    private void alGuardarAlta(AltaUsuario alta) {
        etiquetaInfo.setText("Alta hecha. Contraseña provisional: " + alta.claveProvisional()
                + "\nApúntala y dásela en mano: no se volverá a mostrar.");
        recargarYSeleccionar(alta.ficha().id());
    }

    /** Carga el usuario en el formulario para editarlo. */
    private void editar(FichaUsuario ficha) {
        seleccionado = ficha;
        boolean deBaja = ficha.estado() == EstadoCuenta.BAJA;
        etiquetaFormulario.setText("Editar usuario" + (deBaja ? " (de baja)" : ""));
        campoNombre.setText(ficha.nombre());
        campoApellidos.setText(ficha.apellidos());
        campoTelefono.setText(ficha.telefono());
        campoCorreo.setText(ficha.correo() == null ? "" : ficha.correo());
        comboRol.setValue(ficha.rol());
        // Una cuenta de baja se reactiva eligiendo «Activa» y pulsando «Guardar».
        comboEstado.setValue(deBaja ? null : ficha.estado());
        comboEstado.setDisable(false);
        etiquetaCorreo.setText(deBaja
                ? "Cuenta de baja. Para reactivarla, elige el estado «Activa» y pulsa "
                        + "«Guardar»."
                : ficha.correo() == null ? "Sin correo."
                : ficha.correoVerificado() ? "Correo verificado."
                : "Correo sin verificar.");
        botonBaja.setDisable(deBaja);
        botonGuardar.setDisable(false);
        mostrarError(null);
    }

    private void mostrarLista(List<FichaUsuario> lista) {
        tablaUsuarios.setItems(FXCollections.observableArrayList(lista));
        etiquetaTotal.setText(lista.size() == 1 ? "1 usuario" : lista.size() + " usuarios");
    }

    private void recargarYSeleccionar(long id) {
        String filtro = campoBuscar.getText();
        enSegundoPlano(() -> usuarios.listar(filtro), lista -> {
            String info = etiquetaInfo.getText();
            mostrarLista(lista);
            lista.stream().filter(f -> f.id() == id).findFirst().ifPresent(f -> {
                tablaUsuarios.getSelectionModel().select(f);
                tablaUsuarios.scrollTo(f);
            });
            etiquetaInfo.setText(info);
        });
    }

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
        Thread hilo = new Thread(tarea, "gestion-usuarios");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void mostrarFallo(Throwable error) {
        if (error instanceof ReglaNegocioException) {
            mostrarError(error.getMessage());
        } else if (error instanceof PersistenciaException) {
            LOG.log(Level.WARNING, "Gestión de usuarios sin base de datos", error);
            mostrarError(VistaLogin.SIN_CONEXION);
        } else {
            LOG.log(Level.SEVERE, "Error inesperado en la gestión de usuarios", error);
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

    static String nombreRol(Rol rol) {
        return switch (rol) {
            case ADMINISTRADOR -> "Administrador";
            case EMPLEADO -> "Empleado";
            case CLIENTE -> "Cliente";
        };
    }

    static String nombreEstado(EstadoCuenta estado) {
        return switch (estado) {
            case ACTIVA -> "Activa";
            case INACTIVA -> "Inactiva";
            case BAJA -> "Baja";
        };
    }

    private static ReadOnlyStringWrapper texto(String valor) {
        return new ReadOnlyStringWrapper(valor == null ? "" : valor);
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
}
