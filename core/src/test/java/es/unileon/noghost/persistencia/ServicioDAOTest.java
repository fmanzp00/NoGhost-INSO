package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Lee el catálogo de la MariaDB local (datos de prueba de db/init). Si la BD no está
 * levantada, el test se salta.
 */
class ServicioDAOTest {

    @Test
    void listaLosServiciosActivosDeLaBaseDeDatos() {
        ServicioDAO dao = new ServicioDAO();
        List<Servicio> servicios;
        try {
            servicios = dao.listarActivos();
        } catch (PersistenciaException e) {
            assumeTrue(false, "BD no disponible en " + dao.destino()
                    + ": levántala con «docker compose up -d db»");
            return;
        }

        assertFalse(servicios.isEmpty(), "db/init/90-datos-prueba.sql carga varios servicios");
        assertTrue(servicios.stream().allMatch(Servicio::activo));
    }
}
