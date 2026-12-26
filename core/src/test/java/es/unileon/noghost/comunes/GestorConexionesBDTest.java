package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests con la MariaDB local de docker compose (lee el .env). Si la BD no está levantada se
 * saltan (aparecen como «skipped»), así no rompen la integración continua.
 *
 * <p>Para ejecutarlos: {@code docker compose up -d db} y {@code mvn -pl core test}.
 */
class GestorConexionesBDTest {

    /** Prefijo de los servicios que crean estos tests; se borran al terminar. */
    private static final String PREFIJO = "__prueba_pt0j__";

    private GestorConexiones gestor;
    private DAOPrueba dao;

    @BeforeEach
    void necesitaLaBaseDeDatos() {
        gestor = GestorConexiones.getInstancia();
        assumeTrue(bdDisponible(), "BD no disponible en " + gestor.destino()
                + ": levántala con «docker compose up -d db» para ejecutar este test");
        dao = new DAOPrueba(gestor);
    }

    @AfterEach
    void limpiar() {
        if (dao != null) {
            dao.borrarConPrefijo(PREFIJO);
        }
    }

    @Test
    void conectaALaMariaDBLocal() throws SQLException {
        try (Connection conexion = gestor.obtenerConexion()) {
            assertTrue(conexion.isValid(2));
        }
    }

    @Test
    void unaTransaccionQueFallaSeDeshaceEntera() {
        assertThrows(IllegalStateException.class, () -> gestor.enTransaccion(() -> {
            dao.insertar(PREFIJO + "1");
            dao.insertar(PREFIJO + "2");
            throw new IllegalStateException("fallo a mitad de la transacción");
        }));

        assertEquals(0, dao.contarConPrefijo(PREFIJO));
    }

    @Test
    void unaTransaccionCorrectaGuardaTodo() {
        int insertados = gestor.enTransaccion(() -> {
            dao.insertar(PREFIJO + "1");
            dao.insertar(PREFIJO + "2");
            return 2;
        });

        assertEquals(insertados, dao.contarConPrefijo(PREFIJO));
    }

    @Test
    void unErrorSqlSeConvierteEnPersistenciaException() {
        PersistenciaException error =
                assertThrows(PersistenciaException.class, dao::consultarTablaQueNoExiste);

        assertInstanceOf(SQLException.class, error.getCause());
    }

    private boolean bdDisponible() {
        try (Connection conexion = gestor.obtenerConexion()) {
            return conexion.isValid(2);
        } catch (PersistenciaException | SQLException e) {
            return false;
        }
    }
}
