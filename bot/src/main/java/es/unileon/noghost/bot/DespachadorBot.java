package es.unileon.noghost.bot;

import es.unileon.noghost.comunes.IntegracionException;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.mensajeria.CanalMensajeria;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Despachador de órdenes del bot de Telegram basado en el patrón Command (PT3.E).
 *
 * <p>Selecciona el {@link Comando} correspondiente al mensaje recibido, devuelve una respuesta de
 * ayuda ante entradas desconocidas y captura cualquier error por mensaje para que el bot nunca se
 * detenga.
 */
public class DespachadorBot {

    private static final Logger LOG = Logger.getLogger(DespachadorBot.class.getName());
    static final String MENSAJE_ERROR_TEMPORAL =
            "Ahora mismo no puedo completar esa acción. Inténtalo de nuevo en unos momentos.";

    private final Map<String, Comando> comandos = new LinkedHashMap<>();
    private Comando manejadorTextoLibre;

    /** Registra un comando asociado a una orden (por ejemplo {@code /login} o {@code /reservar}). */
    public DespachadorBot registrar(String orden, Comando comando) {
        if (orden == null || orden.isBlank() || !orden.strip().startsWith("/")) {
            throw new IllegalArgumentException("La orden debe empezar por '/': " + orden);
        }
        Objects.requireNonNull(comando, "comando");
        comandos.put(orden.strip().toLowerCase(Locale.ROOT), comando);
        return this;
    }

    /**
     * Registra un manejador para respuestas de texto sin barra {@code /} dentro de flujos
     * conversacionales paso a paso (como {@code /reservar} o {@code /cancelar}). Si devuelve
     * {@code null} o vacío, el despachador responde con el mensaje de ayuda.
     */
    public DespachadorBot registrarManejadorTextoLibre(Comando manejador) {
        this.manejadorTextoLibre = manejador;
        return this;
    }

    /**
     * Procesa un mensaje entrante eligiendo el comando registrado y devolviendo siempre una
     * respuesta segura para el usuario.
     */
    public String despachar(String chatId, String texto) {
        if (chatId == null || chatId.isBlank()) {
            throw new IllegalArgumentException("El identificador del chat es obligatorio.");
        }
        MensajeEntrada entrada = MensajeEntrada.parsear(chatId, texto);
        Comando comando = entrada.orden().isEmpty()
                ? manejadorTextoLibre
                : comandos.get(entrada.orden());
        if (comando == null) {
            return mensajeAyuda();
        }
        try {
            String respuesta = comando.ejecutar(entrada);
            return (respuesta == null || respuesta.isBlank()) ? mensajeAyuda() : respuesta;
        } catch (ReglaNegocioException e) {
            return e.getMessage();
        } catch (PersistenciaException | IntegracionException e) {
            LOG.log(Level.WARNING, "Error externo atendiendo la orden " + entrada.orden(), e);
            return MENSAJE_ERROR_TEMPORAL;
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Error inesperado atendiendo la orden " + entrada.orden(), e);
            return MENSAJE_ERROR_TEMPORAL;
        }
    }

    /** Procesa el mensaje entrante y envía la respuesta obtenida por el {@link CanalMensajeria}. */
    public void atender(String chatId, String texto, CanalMensajeria canal) {
        Objects.requireNonNull(canal, "canal");
        String respuesta = despachar(chatId, texto);
        canal.enviar(chatId, respuesta);
    }

    /** Texto de ayuda con las órdenes disponibles en el despachador. */
    public String mensajeAyuda() {
        if (comandos.isEmpty()) {
            return "No entiendo ese mensaje. Usa una orden disponible para empezar.";
        }
        return "No entiendo ese mensaje. Órdenes disponibles: " + String.join(", ", comandos.keySet()) + ".";
    }
}
