package es.unileon.noghost.bot;

import es.unileon.noghost.comunes.IntegracionException;
import es.unileon.noghost.mensajeria.CanalMensajeria;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adaptador de la Bot API de Telegram hacia {@link CanalMensajeria} (patrón Adapter, PT3.E).
 *
 * <p>Oculta el protocolo HTTP/JSON de Telegram al resto del sistema, nunca escribe el token en
 * excepciones ni logs y traduce cualquier fallo externo a {@link IntegracionException}.
 */
public class CanalTelegram implements CanalMensajeria {

    private static final String URL_API_BASE = "https://api.telegram.org/bot";
    private static final Duration TIMEOUT_CONEXION = Duration.ofSeconds(10);
    private static final Duration TIMEOUT_PETICION = Duration.ofSeconds(35);

    private static final Pattern PATRON_UPDATE_ID = Pattern.compile("\"update_id\"\\s*:\\s*(-?\\d+)");
    private static final Pattern PATRON_CHAT_ID = Pattern.compile("\"chat\"\\s*:\\s*\\{[^{}]*\"id\"\\s*:\\s*(-?\\d+)");
    private static final Pattern PATRON_TEXTO = Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    /** Abstracción mínima del transporte HTTP para poder probar el adaptador sin red. */
    @FunctionalInterface
    public interface TransporteHttp {
        RespuestaHttp postJson(String url, String cuerpoJson) throws IOException, InterruptedException;
    }

    /** Código de estado y cuerpo devueltos por una llamada HTTP. */
    public record RespuestaHttp(int codigoEstado, String cuerpo) {
    }

    private final String token;
    private final TransporteHttp transporte;

    /** Crea el adaptador con el cliente HTTP estándar de Java 21. */
    public CanalTelegram(String token) {
        this(token, crearTransportePorDefecto());
    }

    /** Crea el adaptador con un transporte inyectado (usado en tests sin red). */
    public CanalTelegram(String token, TransporteHttp transporte) {
        this.token = token == null ? "" : token.strip();
        this.transporte = Objects.requireNonNull(transporte, "transporte");
    }

    private static TransporteHttp crearTransportePorDefecto() {
        HttpClient cliente = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT_CONEXION)
                .build();
        return (url, cuerpoJson) -> {
            HttpRequest peticion = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT_PETICION)
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpoJson))
                    .build();
            HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());
            return new RespuestaHttp(respuesta.statusCode(), respuesta.body());
        };
    }

    @Override
    public boolean estaDisponible() {
        return !token.isBlank();
    }

    @Override
    public void enviar(String destinatario, String texto) {
        enviarConOpciones(destinatario, texto, List.of());
    }

    @Override
    public void enviarConOpciones(String destinatario, String texto, List<String> opciones) {
        comprobarDisponible();
        if (destinatario == null || destinatario.isBlank()) {
            throw new IllegalArgumentException("El destinatario (chat_id) es obligatorio.");
        }
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("El texto del mensaje es obligatorio.");
        }
        StringBuilder json = new StringBuilder();
        json.append("{\"chat_id\":\"").append(escaparJson(destinatario.strip()))
                .append("\",\"text\":\"").append(escaparJson(texto)).append("\"");
        if (opciones != null && !opciones.isEmpty()) {
            json.append(",\"reply_markup\":{\"keyboard\":[");
            for (int i = 0; i < opciones.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                json.append("[{\"text\":\"").append(escaparJson(opciones.get(i))).append("\"}]");
            }
            json.append("],\"resize_keyboard\":true,\"one_time_keyboard\":true}");
        }
        json.append('}');

        invocar("sendMessage", json.toString());
    }

    /**
     * Consulta mensajes nuevos pendientes mediante long-polling ({@code getUpdates}).
     *
     * @param offset          primer {@code update_id} a solicitar (0 para todos los pendientes)
     * @param timeoutSegundos tiempo máximo de espera del servidor de Telegram
     */
    public List<ActualizacionTelegram> obtenerActualizaciones(long offset, int timeoutSegundos) {
        comprobarDisponible();
        int timeoutSeguro = Math.max(0, Math.min(timeoutSegundos, 30));
        String json = "{\"offset\":" + offset + ",\"timeout\":" + timeoutSeguro
                + ",\"allowed_updates\":[\"message\"]}";
        String cuerpo = invocar("getUpdates", json);
        return extraerActualizaciones(cuerpo);
    }

    private String invocar(String metodo, String cuerpoJson) {
        String url = URL_API_BASE + token + "/" + metodo;
        try {
            RespuestaHttp respuesta = transporte.postJson(url, cuerpoJson);
            if (respuesta.codigoEstado() < 200 || respuesta.codigoEstado() >= 300) {
                throw new IntegracionException("Telegram rechazó " + metodo + " con HTTP "
                        + respuesta.codigoEstado() + ".");
            }
            String cuerpo = respuesta.cuerpo() == null ? "" : respuesta.cuerpo();
            if (cuerpo.contains("\"ok\":false")) {
                throw new IntegracionException("Telegram devolvió error lógico al ejecutar " + metodo + ".");
            }
            return cuerpo;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IntegracionException("Llamada interrumpida a Telegram (" + metodo + ").", e);
        } catch (IOException e) {
            throw new IntegracionException("No se pudo conectar con Telegram (" + metodo + ").", e);
        }
    }

    private void comprobarDisponible() {
        if (!estaDisponible()) {
            throw new IntegracionException("TELEGRAM_BOT_TOKEN no está configurado.");
        }
    }

    static List<ActualizacionTelegram> extraerActualizaciones(String cuerpoJson) {
        List<ActualizacionTelegram> resultado = new ArrayList<>();
        if (cuerpoJson == null || cuerpoJson.isBlank()) {
            return resultado;
        }
        Matcher buscadorId = PATRON_UPDATE_ID.matcher(cuerpoJson);
        List<Integer> posiciones = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        while (buscadorId.find()) {
            posiciones.add(buscadorId.start());
            ids.add(Long.parseLong(buscadorId.group(1)));
        }
        for (int i = 0; i < posiciones.size(); i++) {
            int inicio = posiciones.get(i);
            int fin = (i + 1 < posiciones.size()) ? posiciones.get(i + 1) : cuerpoJson.length();
            String bloque = cuerpoJson.substring(inicio, fin);
            Matcher chat = PATRON_CHAT_ID.matcher(bloque);
            Matcher texto = PATRON_TEXTO.matcher(bloque);
            if (chat.find() && texto.find()) {
                resultado.add(new ActualizacionTelegram(
                        ids.get(i), chat.group(1), desescaparJson(texto.group(1))));
            }
        }
        return resultado;
    }

    static String escaparJson(String texto) {
        StringBuilder sb = new StringBuilder(texto.length() + 16);
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    static String desescaparJson(String texto) {
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '\\' && i + 1 < texto.length()) {
                char siguiente = texto.charAt(++i);
                switch (siguiente) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (i + 4 < texto.length()) {
                            String hex = texto.substring(i + 1, i + 5);
                            sb.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(siguiente);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
