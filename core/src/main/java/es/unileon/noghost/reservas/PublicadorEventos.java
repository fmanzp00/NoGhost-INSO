package es.unileon.noghost.reservas;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * El sujeto del patrón <b>Observer</b>: quien cambia una cita publica un {@link EventoCita} y
 * este lo reparte entre todos los {@link ObservadorCita} suscritos, sin saber quiénes son.
 *
 * <p>Así, el controlador que cancela una cita no tiene que llamar uno a uno a la auditoría, a los
 * avisos y a la agenda: publica el evento y cada observador hace lo suyo. Añadir un efecto nuevo
 * es suscribir otro observador, sin tocar el controlador.
 *
 * <p>La aplicación usa una instancia compartida, {@link #getInstancia()}, que ya trae suscrita la
 * auditoría ({@link AuditoriaDeCitas}): así ningún cambio de cita se queda sin registrar. Los
 * tests pueden crear la suya con {@code new PublicadorEventos()}.
 */
public class PublicadorEventos {

    private static final Logger LOG = Logger.getLogger(PublicadorEventos.class.getName());

    private static PublicadorEventos instancia;

    /** Se puede suscribir o desuscribir desde otro hilo mientras se notifica. */
    private final List<ObservadorCita> observadores = new CopyOnWriteArrayList<>();

    /** Publicador vacío, sin observadores (para tests). */
    public PublicadorEventos() {
    }

    /** El publicador compartido por toda la aplicación, con la auditoría ya suscrita. */
    public static synchronized PublicadorEventos getInstancia() {
        if (instancia == null) {
            instancia = new PublicadorEventos();
            instancia.suscribir(new AuditoriaDeCitas());
        }
        return instancia;
    }

    /** Apunta un observador. Si ya estaba apuntado, no hace nada. */
    public void suscribir(ObservadorCita observador) {
        Objects.requireNonNull(observador, "observador");
        if (!observadores.contains(observador)) {
            observadores.add(observador);
        }
    }

    /** Borra un observador. Si no estaba apuntado, no hace nada. */
    public void desuscribir(ObservadorCita observador) {
        observadores.remove(observador);
    }

    /**
     * Entrega el evento a cada observador, en el orden en que se suscribieron. Si uno falla, se
     * anota en el log y los demás lo reciben igualmente: un efecto secundario no debe deshacer
     * el cambio de la cita ni dejar sin aviso al resto.
     */
    public void notificar(EventoCita evento) {
        Objects.requireNonNull(evento, "evento");
        for (ObservadorCita observador : observadores) {
            try {
                observador.actualizar(evento);
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "El observador " + observador.getClass().getSimpleName()
                        + " falló con el evento " + evento.tipo() + " de la cita "
                        + evento.idCita(), e);
            }
        }
    }

    /** Cuántos observadores hay suscritos. */
    public int numeroDeObservadores() {
        return observadores.size();
    }
}
