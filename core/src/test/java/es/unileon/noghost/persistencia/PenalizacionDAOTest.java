package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.antighosting.EstadoPenalizacion;
import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.antighosting.TipoPenalizacion;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.reservas.Cita;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Prueba de integración de {@link PenalizacionDAO} contra MariaDB; se omite si no está arrancada. */
class PenalizacionDAOTest {

    private static boolean bdDisponible;

    @BeforeAll
    static void comprobarBd() {
        try (Connection c = GestorConexiones.getInstancia().obtenerConexion();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM penalizacion LIMIT 1")) {
            ps.executeQuery();
            bdDisponible = true;
        } catch (PersistenciaException | SQLException e) {
            bdDisponible = false;
        }
    }

    @Test
    void guardaConsultaYActualizaEstadoDeUnaPenalizacion() throws SQLException {
        Assumptions.assumeTrue(bdDisponible, "MariaDB con tabla penalizacion no disponible");

        CitaDAO citaDAO = new CitaDAO();
        List<Cita> citas = citaDAO.deCliente(3L);
        Assumptions.assumeFalse(citas.isEmpty(), "Se necesita al menos una cita de prueba");

        Cita cita = citas.getFirst();
        PenalizacionDAO dao = new PenalizacionDAO();
        Penalizacion penalizacion = new Penalizacion(
                0L,
                cita.getId(),
                cita.getCliente().getId(),
                TipoPenalizacion.CANCELACION_TARDIA,
                Porcentaje.de(50),
                Dinero.euros("7.50"),
                EstadoPenalizacion.PENDIENTE,
                LocalDateTime.of(2026, 12, 30, 10, 0),
                "Prueba integración");

        try {
            dao.guardar(penalizacion);
            assertTrue(penalizacion.getId() > 0);

            Optional<Penalizacion> recuperada = dao.buscarPorCita(cita.getId());
            assertTrue(recuperada.isPresent());
            assertEquals(Dinero.euros("7.50"), recuperada.get().getImporteDinero());
            assertEquals(EstadoPenalizacion.PENDIENTE, recuperada.get().getEstado());

            penalizacion.marcarPagada();
            dao.actualizarEstado(penalizacion);
            assertEquals(EstadoPenalizacion.PAGADA,
                    dao.buscarPorCita(cita.getId()).orElseThrow().getEstado());
        } finally {
            try (Connection c = GestorConexiones.getInstancia().obtenerConexion();
                 PreparedStatement borrado = c.prepareStatement("DELETE FROM penalizacion WHERE id_cita = ?")) {
                borrado.setLong(1, cita.getId());
                borrado.executeUpdate();
            }
        }
    }
}
