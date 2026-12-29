package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Prueba de integración de {@link TelegramVinculacionDAO} contra MariaDB; se omite si no está disponible. */
class TelegramVinculacionDAOTest {

    private final TelegramVinculacionDAO dao = new TelegramVinculacionDAO();

    @BeforeEach
    void comprobarBd() {
        boolean disponible;
        try {
            dao.buscarChatPorCliente(0L);
            disponible = true;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "MariaDB con tabla vinculacion_telegram no disponible");
    }

    @Test
    void vinculaConsultaYDesvinculaUnChatEnTransaccionDeshecha() {
        RuntimeException deshacer = new RuntimeException("deshacer test");
        RuntimeException lanzada = assertThrows(RuntimeException.class,
                () -> GestorConexiones.getInstancia().enTransaccion(() -> {
                    dao.vincular(3L, "chat-test-999", LocalDateTime.of(2027, 1, 3, 10, 0));

                    assertEquals(Optional.of(3L), dao.buscarIdClientePorChat("chat-test-999"));
                    assertEquals(Optional.of("chat-test-999"), dao.buscarChatPorCliente(3L));
                    assertTrue(dao.desvincularPorChat("chat-test-999"));
                    assertFalse(dao.desvincularPorChat("chat-test-999"));
                    assertTrue(dao.buscarChatPorCliente(3L).isEmpty());
                    throw deshacer;
                }));
        if (lanzada != deshacer) {
            throw lanzada;
        }
    }
}
