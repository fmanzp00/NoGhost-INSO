package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.ServicioDAO;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ControladorNegocioTest {

    @Test
    void devuelveLosServiciosQueDaElDAO() {
        List<Servicio> servicios =
                List.of(new Servicio(1, "Corte", 30, new BigDecimal("12.50"), true));
        ServicioDAO dao = new ServicioDAO() {
            @Override
            public List<Servicio> listarActivos() {
                return servicios;
            }
        };

        assertEquals(servicios, new ControladorNegocio(dao).listarServiciosActivos());
    }

    @Test
    void envuelveLaSQLExceptionEnPersistenciaExceptionConSuCausa() {
        SQLException causa = new SQLException("Connection refused");
        ServicioDAO dao = new ServicioDAO() {
            @Override
            public List<Servicio> listarActivos() throws SQLException {
                throw causa;
            }
        };
        ControladorNegocio controlador = new ControladorNegocio(dao);

        PersistenciaException error =
                assertThrows(PersistenciaException.class, controlador::listarServiciosActivos);

        assertSame(causa, error.getCause());
    }
}
