package es.unileon.noghost.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.IntegracionException;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class CanalTelegramTest {

    @Test
    void sinTokenNoEstaDisponibleYRechazaEnviar() {
        CanalTelegram canal = new CanalTelegram("   ", (u, b) -> new CanalTelegram.RespuestaHttp(200, "{\"ok\":true}"));

        assertFalse(canal.estaDisponible());
        assertThrows(IntegracionException.class, () -> canal.enviar("123", "Hola"));
    }

    @Test
    void enviaMensajeYOpcionesEscapandoJsonCorrectamente() {
        AtomicReference<String> urlCapturada = new AtomicReference<>();
        AtomicReference<String> jsonCapturado = new AtomicReference<>();
        CanalTelegram canal = new CanalTelegram("TOKEN-PRUEBA", (url, json) -> {
            urlCapturada.set(url);
            jsonCapturado.set(json);
            return new CanalTelegram.RespuestaHttp(200, "{\"ok\":true}");
        });

        assertTrue(canal.estaDisponible());
        canal.enviarConOpciones("555001", "Línea 1\n\"Cita\"", List.of("SI", "NO"));

        assertTrue(urlCapturada.get().endsWith("/sendMessage"));
        assertTrue(jsonCapturado.get().contains("\"chat_id\":\"555001\""));
        assertTrue(jsonCapturado.get().contains("Línea 1\\n\\\"Cita\\\""));
        assertTrue(jsonCapturado.get().contains("\"reply_markup\""));
        assertTrue(jsonCapturado.get().contains("\"SI\""));
    }

    @Test
    void extraeActualizacionesDeGetUpdatesConTextoEscapado() {
        String respuestaApi = """
                {"ok":true,"result":[
                  {"update_id":101,"message":{"message_id":1,"chat":{"id":555001,"type":"private"},"text":"/login cliente@noghost.local Clave123!"}},
                  {"update_id":102,"message":{"message_id":2,"chat":{"id":555002,"type":"private"},"text":"Hola\\n\\"mundo\\""}}
                ]}
                """;
        CanalTelegram canal = new CanalTelegram("TOKEN-PRUEBA",
                (url, json) -> new CanalTelegram.RespuestaHttp(200, respuestaApi));

        List<ActualizacionTelegram> actualizaciones = canal.obtenerActualizaciones(100, 10);

        assertEquals(2, actualizaciones.size());
        assertEquals(101L, actualizaciones.get(0).updateId());
        assertEquals("555001", actualizaciones.get(0).chatId());
        assertEquals("/login cliente@noghost.local Clave123!", actualizaciones.get(0).texto());
        assertEquals(102L, actualizaciones.get(1).updateId());
        assertEquals("Hola\n\"mundo\"", actualizaciones.get(1).texto());
    }

    @Test
    void convierteErroresHttpYDeRedEnIntegracionExceptionSinFiltrarElToken() {
        CanalTelegram http500 = new CanalTelegram("SECRETO-NO-FILTRAR",
                (url, json) -> new CanalTelegram.RespuestaHttp(500, "{\"ok\":false}"));
        IntegracionException errorHttp =
                assertThrows(IntegracionException.class, () -> http500.enviar("123", "Hola"));
        assertFalse(errorHttp.getMessage().contains("SECRETO-NO-FILTRAR"));

        CanalTelegram sinRed = new CanalTelegram("SECRETO-NO-FILTRAR", (url, json) -> {
            throw new IOException("Connection refused");
        });
        IntegracionException errorRed =
                assertThrows(IntegracionException.class, () -> sinRed.enviar("123", "Hola"));
        assertFalse(errorRed.getMessage().contains("SECRETO-NO-FILTRAR"));
    }
}
