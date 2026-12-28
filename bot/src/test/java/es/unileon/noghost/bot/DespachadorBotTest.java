package es.unileon.noghost.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.mensajeria.CanalMensajeria;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DespachadorBotTest {

    private DespachadorBot despachador;

    @BeforeEach
    void preparar() {
        despachador = new DespachadorBot()
                .registrar("/login", m -> "Login recibido: " + m.argumentos())
                .registrar("/reservar", m -> "Iniciando reserva para " + m.chatId())
                .registrar("/fallo-regla", m -> {
                    throw new ReglaNegocioException("Credenciales incorrectas.");
                })
                .registrar("/fallo-bd", m -> {
                    throw new PersistenciaException("Sin conexión");
                })
                .registrar("/fallo-inesperado", m -> {
                    throw new IllegalStateException("Error interno");
                });
    }

    @Test
    void eligeElComandoCorrectoAceptandoMayusculasYMencionAlBot() {
        assertEquals(
                "Login recibido: cliente@noghost.local",
                despachador.despachar("1001", "/LOGIN@NoGhostBot cliente@noghost.local"));
        assertEquals(
                "Iniciando reserva para 1001",
                despachador.despachar("1001", "  /reservar  "));
    }

    @Test
    void textoSinSentidoRecibeAyudaYNoTiraElBot() {
        String respuestaTexto = despachador.despachar("1001", "hola que tal");
        String respuestaVacia = despachador.despachar("1001", "   ");
        String respuestaNula = despachador.despachar("1001", null);
        String respuestaDesconocida = despachador.despachar("1001", "/inventado");

        assertTrue(respuestaTexto.contains("/login"));
        assertTrue(respuestaTexto.contains("/reservar"));
        assertEquals(respuestaTexto, respuestaVacia);
        assertEquals(respuestaTexto, respuestaNula);
        assertEquals(respuestaTexto, respuestaDesconocida);
    }

    @Test
    void erroresDeNegocioYErroresInternosSeContienenSinTumbarElBot() {
        assertEquals("Credenciales incorrectas.",
                despachador.despachar("1001", "/fallo-regla"));
        assertEquals(DespachadorBot.MENSAJE_ERROR_TEMPORAL,
                despachador.despachar("1001", "/fallo-bd"));
        assertEquals(DespachadorBot.MENSAJE_ERROR_TEMPORAL,
                despachador.despachar("1001", "/fallo-inesperado"));
    }

    @Test
    void atenderEnviaLaRespuestaPorElCanalDeMensajeria() {
        List<String> enviados = new ArrayList<>();
        CanalMensajeria canalFalso = (destinatario, texto) -> enviados.add(destinatario + ":" + texto);

        despachador.atender("chat-42", "/reservar", canalFalso);

        assertEquals(List.of("chat-42:Iniciando reserva para chat-42"), enviados);
    }
}
