package es.unileon.noghost.mensajeria;

/**
 * Entrega un aviso al cliente (patrón Decorator, RF-22). El componente base es
 * {@link NotificadorPanel}, y los decoradores como {@link DecoradorTelegram} le añaden más
 * canales sin cambiarlo.
 */
public interface Notificador {

    /**
     * @throws es.unileon.noghost.comunes.PersistenciaException si no se puede guardar en el panel
     */
    void enviar(Notificacion n);
}
