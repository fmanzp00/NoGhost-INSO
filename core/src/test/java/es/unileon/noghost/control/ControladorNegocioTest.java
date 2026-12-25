package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.AgendaDAO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ControladorNegocioTest {

    private static final Servicio CORTE =
            new Servicio(1, "Corte", 30, new BigDecimal("12.50"), true);
    private static final Servicio CEJAS =
            new Servicio(2, "Cejas", 15, new BigDecimal("8.50"), false);

    /** DAO en memoria: no conecta con ninguna base de datos. */
    private static class AgendaDAOFalso extends AgendaDAO {

        private final List<Servicio> servicios = new ArrayList<>(List.of(CORTE, CEJAS));
        private final List<Servicio> guardados = new ArrayList<>();
        private PersistenciaException fallo;

        @Override
        public List<Servicio> listarServicios() {
            if (fallo != null) {
                throw fallo;
            }
            return List.copyOf(servicios);
        }

        @Override
        public void guardarServicio(Servicio s) {
            guardados.add(s);
            servicios.add(s);
        }
    }

    private final AgendaDAOFalso dao = new AgendaDAOFalso();
    private final ControladorNegocio controlador = new ControladorNegocio(dao);

    @Test
    void abrirCatalogoDevuelveActivosEInactivos() {
        assertEquals(List.of(CORTE, CEJAS), controlador.abrirCatalogo());
    }

    @Test
    void listarServiciosActivosFiltra() {
        assertEquals(List.of(CORTE), controlador.listarServiciosActivos());
    }

    @Test
    void crearServicioLoGuardaEnElDAO() {
        Servicio nuevo = controlador.crearServicio(
                "Manicura", "Con esmaltado", new BigDecimal("20"), 45, true);

        assertEquals(List.of(nuevo), dao.guardados);
        assertEquals("Con esmaltado", nuevo.descripcion());
    }

    @Test
    void nombreDuplicadoNoSeGuarda() {
        assertThrows(ReglaNegocioException.class,
                () -> controlador.crearServicio("corte", "", BigDecimal.TEN, 30, true));

        assertTrue(dao.guardados.isEmpty());
    }

    @Test
    void fallaElDaoPropagaPersistenciaException() {
        dao.fallo = new PersistenciaException("Sin conexión");

        assertSame(dao.fallo,
                assertThrows(PersistenciaException.class, controlador::abrirCatalogo));
    }
}
