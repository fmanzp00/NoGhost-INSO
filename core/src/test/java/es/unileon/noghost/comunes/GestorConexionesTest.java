package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests que NO necesitan la base de datos: apuntan a un puerto donde no hay nada escuchando,
 * así que equivalen a tener la BD parada. Se ejecutan siempre, también en la integración
 * continua.
 */
class GestorConexionesTest {

    private static final String CONTRASENA = "contrasena-que-nunca-debe-salir";

    /** Configuración que apunta a 127.0.0.1:1, donde no hay ninguna base de datos. */
    private static final ConfiguracionSistema SIN_BD = new ConfiguracionSistema(
            Map.of(),
            Map.of("DB_HOST", "127.0.0.1", "DB_PORT", "1", "DB_NAME", "noghost",
                    "DB_USER", "noghost", "DB_PASSWORD", CONTRASENA));

    /** Guarda todo lo que escriben en el log las clases de NoGhost durante el test. */
    private final Logger logNoGhost = Logger.getLogger("es.unileon.noghost");
    private final List<LogRecord> registros = new ArrayList<>();
    private final Handler capturador = new Handler() {
        @Override
        public void publish(LogRecord registro) {
            registros.add(registro);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeEach
    void capturarLog() {
        capturador.setLevel(Level.ALL);
        logNoGhost.addHandler(capturador);
    }

    @AfterEach
    void dejarDeCapturarLog() {
        logNoGhost.removeHandler(capturador);
    }

    @Test
    void esSingletonGetInstanciaDevuelveSiempreElMismo() {
        assertSame(GestorConexiones.getInstancia(), GestorConexiones.getInstancia());
    }

    @Test
    void conLaBdParadaUnDaoLanzaPersistenciaException() {
        DAOPrueba dao = new DAOPrueba(new GestorConexiones(SIN_BD));

        PersistenciaException error =
                assertThrows(PersistenciaException.class, () -> dao.contarConPrefijo("x"));

        assertInstanceOf(SQLException.class, error.getCause());
    }

    @Test
    void conLaBdParadaUnaTransaccionLanzaPersistenciaException() {
        GestorConexiones gestor = new GestorConexiones(SIN_BD);

        assertThrows(PersistenciaException.class, () -> gestor.enTransaccion(() -> { }));
    }

    @Test
    void ningunaContrasenaApareceEnElLogNiEnLosErrores() {
        GestorConexiones gestor = new GestorConexiones(SIN_BD);
        DAOPrueba dao = new DAOPrueba(gestor);

        PersistenciaException error =
                assertThrows(PersistenciaException.class, () -> dao.contarConPrefijo("x"));

        assertFalse(registros.isEmpty(), "Se esperaba algún mensaje en el log");
        for (LogRecord registro : registros) {
            assertFalse(registro.getMessage().contains(CONTRASENA),
                    "Contraseña en el log: " + registro.getMessage());
            assertNingunMensajeContieneLaContrasena(registro.getThrown());
        }
        assertNingunMensajeContieneLaContrasena(error);
        assertFalse(gestor.destino().contains(CONTRASENA));
    }

    /** Recorre la excepción y sus causas: ningún mensaje puede llevar la contraseña. */
    private static void assertNingunMensajeContieneLaContrasena(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            assertFalse(String.valueOf(t.getMessage()).contains(CONTRASENA),
                    "Contraseña en el mensaje de error: " + t.getMessage());
        }
    }
}
