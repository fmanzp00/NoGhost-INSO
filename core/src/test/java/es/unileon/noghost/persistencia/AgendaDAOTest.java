package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
                     conexion.prepareStatement("DELETE FROM servicio WHERE nombre = ?")) {
            sentencia.setString(1, nombre);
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

    private static Connection abrirConexion() throws SQLException {
        Configuracion config = Configuracion.cargar();
        String url = "jdbc:mariadb://" + config.get("DB_HOST", "localhost") + ":"
                + config.get("DB_PORT", "3306") + "/" + config.get("DB_NAME", "noghost")
                + "?connectTimeout=3000";
        return DriverManager.getConnection(
                url, config.get("DB_USER", "noghost"), config.get("DB_PASSWORD", ""));
    }
}
