package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.mensajeria.AvisoDelPanel;
import es.unileon.noghost.mensajeria.MensajePersonalizado;
import es.unileon.noghost.usuarios.Cliente;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * El panel de avisos contra la MariaDB local (db/init/40-avisos.sql), con el cliente de prueba
 * 3. Cada test se deshace al final. Si la BD no está o le falta la tabla, se salta.
 */
class NotificacionDAOTest {

    private static final Cliente CARLOS = new Cliente(3L, "Carlos", "Cliente", "600000003",
            "cliente@noghost.local", true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1),
            Canal.ESCRITORIO, false);
    private static final LocalDateTime ANTES = LocalDateTime.of(2026, 12, 28, 9, 30);
    private static final LocalDateTime DESPUES = LocalDateTime.of(2026, 12, 28, 11, 45);

    private final NotificacionDAO dao = new NotificacionDAO();

    @BeforeEach
    void comprobarBD() {
        boolean disponible;
        try {
            dao.delPanel(0);
            disponible = true;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "BD no disponible o sin la tabla notificacion en "
                + dao.destino() + ": carga db/init/40-avisos.sql");
    }

    @Test
    void guardaLosAvisosYLosDevuelveDelMasNuevoAlMasViejo() {
        enTransaccionDeshecha(() -> {
            int antes = dao.delPanel(3).size();
            MensajePersonalizado viejo = new MensajePersonalizado(CARLOS, ANTES, "Primero");
            MensajePersonalizado nuevo = new MensajePersonalizado(CARLOS, DESPUES, "Segundo");
            nuevo.marcarEnviadaPorTelegram();

            dao.guardar(viejo);
            dao.guardar(nuevo);

            assertNotNull(viejo.getId());
            List<AvisoDelPanel> panel = dao.delPanel(3);
            assertEquals(antes + 2, panel.size());
            AvisoDelPanel primero = panel.get(0);
            assertEquals(nuevo.getId(), primero.id());
            assertEquals("Segundo", primero.texto());
            assertEquals(MensajePersonalizado.TIPO, primero.tipo());
            assertEquals(DESPUES, primero.fechaHora());
            assertTrue(primero.enviadaPorTelegram());
            assertFalse(primero.mostradaEnPanel());
            assertEquals("Primero", panel.get(1).texto());
            assertFalse(panel.get(1).enviadaPorTelegram());
        });
    }

    @Test
    void unClienteQueNoExisteNoPuedeRecibirAvisos() {
        Cliente fantasma = new Cliente(999_999L, "Nadie", "", "699999990", null, false, null,
                EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        assertThrows(PersistenciaException.class,
                () -> dao.guardar(new MensajePersonalizado(fantasma, ANTES, "Hola")));
    }

    private static void enTransaccionDeshecha(Runnable comprobaciones) {
        RuntimeException deshacer = new RuntimeException("deshacer el test");
        RuntimeException lanzada = assertThrows(RuntimeException.class,
                () -> GestorConexiones.getInstancia().enTransaccion(() -> {
                    comprobaciones.run();
                    throw deshacer;
                }));
        if (lanzada != deshacer) {
            throw lanzada;
        }
    }
}
