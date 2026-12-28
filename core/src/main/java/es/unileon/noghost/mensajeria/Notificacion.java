package es.unileon.noghost.mensajeria;

import es.unileon.noghost.usuarios.Cliente;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Aviso para un cliente (DCD, paquete Comunicaciones). Cada tipo de aviso es una subclase que
 * compone su propio texto; los {@link Notificador} lo entregan sin saber de qué tipo es.
 *
 * <p>Siempre acaba en el panel de avisos del cliente y, si tiene Telegram vinculado, también
 * en su chat (RF-22, patrón Decorator).
 */
public abstract class Notificacion {

    private Long id;
    private final Cliente destinatario;
    private final LocalDateTime fechaHora;
    private boolean mostradaEnPanel;
    private boolean enviadaPorTelegram;

    protected Notificacion(Cliente destinatario, LocalDateTime fechaHora) {
        this.destinatario = Objects.requireNonNull(destinatario, "destinatario");
        if (destinatario.getId() == null) {
            throw new IllegalArgumentException("El cliente del aviso tiene que estar guardado");
        }
        this.fechaHora = Objects.requireNonNull(fechaHora, "fechaHora");
    }

    /** El texto que lee el cliente, igual en el panel y en Telegram. */
    public abstract String componerTexto();

    /** Clase de aviso que se guarda en la BD: CAMBIO_CITA, PENALIZACION, PERSONALIZADO... */
    public abstract String getTipo();

    /** El cliente ya lo ha visto en su panel. */
    public void marcarMostrada() {
        this.mostradaEnPanel = true;
    }

    /** Se ha entregado también al chat de Telegram del cliente. */
    public void marcarEnviadaPorTelegram() {
        this.enviadaPorTelegram = true;
    }

    /** Lo pone el DAO al guardarla. */
    public void asignarId(long nuevoId) {
        if (id != null) {
            throw new IllegalStateException("El aviso ya tiene asignado el id " + id + ".");
        }
        this.id = nuevoId;
    }

    public Long getId() {
        return id;
    }

    public Cliente getDestinatario() {
        return destinatario;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public boolean isMostradaEnPanel() {
        return mostradaEnPanel;
    }

    public boolean isEnviadaPorTelegram() {
        return enviadaPorTelegram;
    }
}
