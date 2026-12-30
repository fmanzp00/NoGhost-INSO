package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Escribe en el catálogo de la MariaDB local y borra al terminar lo que crea. Si la BD no está
 * levantada, los tests se saltan.
 */
class AgendaDAOTest {

    private static final String EDITADO = " (editado)";

    private final AgendaDAO dao = new AgendaDAO();
    private final String nombre = "__prueba_agenda__" + System.nanoTime();
    private boolean hayBaseDeDatos;

    @BeforeEach
    void necesitaLaBaseDeDatos() throws SQLException {
        // Solo se salta si no se puede conectar: un fallo del esquema debe hacer fallar el test.
        try (Connection conexion = GestorConexiones.getInstancia().obtenerConexion()) {
            hayBaseDeDatos = true;
        } catch (PersistenciaException e) {
            assumeTrue(false, "BD no disponible en " + dao.destino()
                    + ": levántala con «docker compose up -d db»");
        }
    }

    @AfterEach
    void borrarServiciosDePrueba() {
        if (hayBaseDeDatos) {
            new Limpieza().borrar(nombre, nombre + EDITADO);
        }
    }

    @Test
    void guardarServicioYLeerlo() {
        dao.guardarServicio(new Servicio(
                0, nombre, "Descripción de prueba", 45, new BigDecimal("12.50"), false));

        Servicio leido = buscarPorNombre();

        assertEquals(new Servicio(leido.id(), nombre, "Descripción de prueba", 45,
                new BigDecimal("12.50"), false), leido);
    }

    @Test
    void actualizarServicioYLeerloPorId() {
        long id = guardarDePrueba();
        Servicio cambiado = new Servicio(
                id, nombre + EDITADO, "Otra descripción", 60, new BigDecimal("20.00"), true);

        dao.actualizarServicio(cambiado);

        assertEquals(cambiado, dao.buscarServicio(id).orElseThrow());
    }

    @Test
    void desactivarPersisteActivoFalse() {
        long id = guardarDePrueba();

        dao.actualizarServicio(dao.buscarServicio(id).orElseThrow().desactivar());

        assertFalse(dao.buscarServicio(id).orElseThrow().activo());
    }

    private long guardarDePrueba() {
        dao.guardarServicio(new Servicio(0, nombre, 45, new BigDecimal("12.50"), true));
        return buscarPorNombre().id();
    }

    private Servicio buscarPorNombre() {
        return dao.listarServicios().stream()
                .filter(s -> s.nombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    /** La aplicación nunca borra servicios (RF-08): solo lo hace el test con los suyos. */
    private static final class Limpieza extends DAOBase {
        void borrar(String original, String editado) {
            ejecutar("borrar los servicios de prueba", conexion -> {
                try (PreparedStatement sentencia = conexion.prepareStatement(
                        "DELETE FROM servicio WHERE nombre IN (?, ?)")) {
                    sentencia.setString(1, original);
                    sentencia.setString(2, editado);
                    return sentencia.executeUpdate();
                }
            });
        }
    }
}
