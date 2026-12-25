package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import es.unileon.noghost.config.Configuracion;
import es.unileon.noghost.negocio.Servicio;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Prueba de integración contra la MariaDB local; se salta si no está disponible. */
class AgendaDAOTest {

    private static final String EDITADO = " (editado)";

    private final String nombre = "Prueba DAO " + System.nanoTime();

    @BeforeAll
    static void comprobarBaseDatos() {
        try (Connection conexion = abrirConexion()) {
            // Basta con poder conectar.
        } catch (SQLException e) {
            Assumptions.assumeTrue(false, "Sin MariaDB local: se salta");
        }
    }

    @AfterEach
    void borrarServicioDePrueba() throws SQLException {
        try (Connection conexion = abrirConexion();
             PreparedStatement sentencia =
                     conexion.prepareStatement("DELETE FROM servicio WHERE nombre IN (?, ?)")) {
            sentencia.setString(1, nombre);
            sentencia.setString(2, nombre + EDITADO);
            sentencia.executeUpdate();
        }
    }

    @Test
    void guardarServicioYLeerlo() {
        AgendaDAO dao = new AgendaDAO();
        Servicio servicio = new Servicio(
                0, nombre, "Descripción de prueba", 45, new BigDecimal("12.50"), false);

        dao.guardarServicio(servicio);

        Servicio leido = dao.listarServicios().stream()
                .filter(s -> s.nombre().equals(nombre))
                .findFirst()
                .orElseThrow();
        assertEquals(new Servicio(leido.id(), nombre, "Descripción de prueba", 45,
                new BigDecimal("12.50"), false), leido);
    }

    @Test
    void actualizarServicioYLeerloPorId() {
        AgendaDAO dao = new AgendaDAO();
        long id = guardarDePrueba(dao);
        Servicio cambiado = new Servicio(
                id, nombre + EDITADO, "Otra descripción", 60, new BigDecimal("20.00"), true);

        dao.actualizarServicio(cambiado);

        assertEquals(cambiado, dao.buscarServicio(id).orElseThrow());
    }

    @Test
    void desactivarPersisteActivoFalse() {
        AgendaDAO dao = new AgendaDAO();
        long id = guardarDePrueba(dao);

        dao.actualizarServicio(dao.buscarServicio(id).orElseThrow().desactivar());

        assertFalse(dao.buscarServicio(id).orElseThrow().activo());
    }

    private long guardarDePrueba(AgendaDAO dao) {
        dao.guardarServicio(new Servicio(0, nombre, 45, new BigDecimal("12.50"), true));
        return dao.listarServicios().stream()
                .filter(s -> s.nombre().equals(nombre))
                .findFirst()
                .orElseThrow()
                .id();
    }

    private static Connection abrirConexion() throws SQLException {
        Configuracion config = Configuracion.cargar();
        String url = "jdbc:mariadb://" + config.get("DB_HOST", "localhost") + ":"
                + config.get("DB_PORT", "3306") + "/" + config.get("DB_NAME", "noghost")
                + "?connectTimeout=3000";
        return DriverManager.getConnection(
                url, config.get("DB_USER", "noghost"), config.get("DB_PASSWORD", ""));
    }
}
