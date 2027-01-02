package es.unileon.noghost.app.vista;

import es.unileon.noghost.control.ControladorRegistro;
import es.unileon.noghost.control.SolicitudRegistro;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Cambia lo que muestra la ventana: la pantalla de inicio de sesión o la ventana principal.
 *
 * <p>Al cambiar, se sustituye la escena entera, así que tras cerrar sesión no queda ninguna vista
 * anterior a la que volver (CU-44).
 */
public class Navegacion {

    /**
     * Lo que se ve debajo de la barra de sesión al entrar como personal del local: las pestañas
     * de la agenda (RF-33) y del catálogo de servicios (RF-08).
     */
    static final String CONTENIDO_PRINCIPAL = "principal.fxml";
    /** Lo que se ve debajo de la barra de sesión al entrar como cliente (RF-43). */
    static final String CONTENIDO_CLIENTE = "mis-citas.fxml";

    private final Stage ventana;

    public Navegacion(Stage ventana) {
        this.ventana = ventana;
    }

    /** Pantalla de inicio de sesión (CU-01). */
    public void mostrarLogin() {
        mostrarLogin(null);
    }

    /** Pantalla de inicio de sesión con un aviso arriba (por ejemplo, tras no aceptar RF-41). */
    public void mostrarLogin(String aviso) {
        FXMLLoader cargador = cargador("login.fxml");
        Parent raiz = cargar(cargador);
        VistaLogin vista = cargador.getController();
        vista.setNavegacion(this);
        vista.mostrarAviso(aviso);

        ventana.setTitle("NoGhost · Iniciar sesión");
        ventana.setScene(new Scene(raiz, 420, 440));
        ventana.centerOnScreen();
    }

    /** Formulario de alta de un cliente nuevo (CU-06). */
    public void mostrarRegistro() {
        ControladorRegistro controlador = new ControladorRegistro();
        FXMLLoader cargador = cargador("registro.fxml");
        cargador.setControllerFactory(tipo -> new VistaRegistro(controlador));
        Parent raiz = cargar(cargador);
        cargador.<VistaRegistro>getController().setNavegacion(this);

        ventana.setTitle("NoGhost · Crear cuenta");
        ventana.setScene(new Scene(raiz, 560, 480));
        ventana.centerOnScreen();
    }

    /** Condiciones de privacidad que el cliente acepta en su primer acceso (CU-41). */
    public void mostrarPrivacidad() {
        mostrarCondiciones(cargador("privacidad.fxml"));
    }

    /**
     * Condiciones de privacidad durante el alta (CU-06 paso 5): al aceptarlas se guarda la
     * cuenta; si no, no se guarda nada.
     */
    public void mostrarPrivacidadAlta(ControladorRegistro registro, SolicitudRegistro solicitud) {
        FXMLLoader cargador = cargador("privacidad.fxml");
        cargador.setControllerFactory(tipo -> new VistaPrivacidad(registro, solicitud));
        mostrarCondiciones(cargador);
    }

    private void mostrarCondiciones(FXMLLoader cargador) {
        Parent raiz = cargar(cargador);
        cargador.<VistaPrivacidad>getController().setNavegacion(this);

        ventana.setTitle("NoGhost · Condiciones de privacidad");
        ventana.setScene(new Scene(raiz, 640, 520));
        ventana.centerOnScreen();
    }

    /** Ventana principal del usuario que acaba de iniciar sesión. */
    public void mostrarPrincipal() {
        FXMLLoader cargador = cargador("ventana-principal.fxml");
        Parent raiz = cargar(cargador);
        String vistaContenido = vistaInicialParaSesion();
        Parent contenido = cargar(cargador(vistaContenido));
        cargador.<VistaPrincipal>getController().mostrar(this, contenido);

        ventana.setTitle("NoGhost");
        ventana.setScene(new Scene(raiz, 1280, 720));
        ventana.centerOnScreen();
    }

    /**
     * Reserva presencial o telefónica (RF-42, CU-42) en una ventana modal sobre la principal: al
     * cerrarla, la ventana principal sigue igual.
     */
    public void abrirReservaPresencial() {
        FXMLLoader cargador = cargador("reserva-presencial.fxml");
        Parent raiz = cargar(cargador);
        Stage dialogo = new Stage();
        dialogo.initOwner(ventana);
        dialogo.initModality(Modality.WINDOW_MODAL);
        cargador.<VistaReservaPresencial>getController().setVentana(dialogo);

        dialogo.setTitle("NoGhost · Nueva reserva en el local");
        dialogo.setScene(new Scene(raiz, 620, 660));
        dialogo.show();
    }

    /** RF-11, CU-11: gestión de usuarios y roles, solo para administradores. */
    public void abrirUsuarios() {
        FXMLLoader cargador = cargador("usuarios.fxml");
        Parent raiz = cargar(cargador);
        Stage dialogo = new Stage();
        dialogo.initOwner(ventana);
        dialogo.initModality(Modality.WINDOW_MODAL);
        cargador.<VistaUsuarios>getController().setVentana(dialogo);

        dialogo.setTitle("NoGhost · Usuarios");
        dialogo.setScene(new Scene(raiz, 960, 600));
        dialogo.show();
    }

    private static String vistaInicialParaSesion() {
        SesionUsuario sesion = SesionUsuario.getInstancia();
        if (sesion.estaIniciada() && sesion.getUsuario() instanceof Cliente) {
            return CONTENIDO_CLIENTE;
        }
        return CONTENIDO_PRINCIPAL;
    }

    private static FXMLLoader cargador(String fxml) {
        URL recurso = Navegacion.class.getResource(fxml);
        if (recurso == null) {
            throw new IllegalStateException("No se encuentra la vista " + fxml);
        }
        return new FXMLLoader(recurso);
    }

    private static Parent cargar(FXMLLoader cargador) {
        try {
            return cargador.load();
        } catch (IOException e) {
            throw new UncheckedIOException("No se puede cargar " + cargador.getLocation(), e);
        }
    }
}
