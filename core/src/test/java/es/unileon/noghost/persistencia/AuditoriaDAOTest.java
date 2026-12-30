package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Auditoría contra la MariaDB local (db/init/12-auditoria.sql). La tabla no deja borrar, así
 * que cada test trabaja dentro de una transacción que se deshace al final: no queda nada en la
 * BD. Si la BD no está o le falta la tabla, los tests se saltan.
 */
class AuditoriaDAOTest {

    private static final LocalDateTime INSTANTE =
            LocalDateTime.of(2026, 12, 27, 13, 5, 7, 123_000_000);

    private final AuditoriaDAO dao = new AuditoriaDAO();
    private final SqlDirecto sql = new SqlDirecto();

    @BeforeEach
    void comprobarBD() {
        boolean disponible;
        try {
            dao.buscarPorId(0);
            disponible = true;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "BD no disponible o sin la tabla registro_auditoria en "
                + dao.destino() + ": «docker compose down -v && docker compose up -d db»");
    }

    @Test
    void guardaYLeeUnRegistroCompleto() {
        enTransaccionDeshecha(() -> {
            long id = dao.insertar(new RegistroAuditoria(null, INSTANTE, 1L, "CITA_CANCELADA",
                    "cita:12", "PENDIENTE", "CANCELADA", "El cliente avisó por teléfono",
                    RegistroAuditoria.CORRECTO));

            RegistroAuditoria leido = dao.buscarPorId(id).orElseThrow();
            assertEquals(id, leido.id());
            assertEquals(INSTANTE, leido.fechaHora());
            assertEquals(1L, leido.idEjecutor());
            assertEquals("CITA_CANCELADA", leido.tipoAccion());
            assertEquals("cita:12", leido.entidadAfectada());
            assertEquals("PENDIENTE", leido.valorAnterior());
            assertEquals("CANCELADA", leido.valorNuevo());
            assertEquals("El cliente avisó por teléfono", leido.justificacion());
            assertEquals(RegistroAuditoria.CORRECTO, leido.resultado());
        });
    }

    @Test
    void unAccesoDeAlguienDesconocidoSeGuardaSinEjecutor() {
        enTransaccionDeshecha(() -> {
            long id = dao.insertar(new RegistroAuditoria(null, INSTANTE, null, "INICIO_SESION",
                    "usuario:desconocido", null, null, "identificador desconocido",
                    RegistroAuditoria.RECHAZADO));

            RegistroAuditoria leido = dao.buscarPorId(id).orElseThrow();
            assertNull(leido.idEjecutor());
            assertNull(leido.valorAnterior());
            assertEquals(RegistroAuditoria.RECHAZADO, leido.resultado());
        });
    }

    @Test
    void laBaseDeDatosNoDejaModificarNiBorrarUnRegistro() {
        enTransaccionDeshecha(() -> {
            long id = dao.insertar(new RegistroAuditoria(null, INSTANTE, 1L, "INICIO_SESION",
                    "usuario:1", null, null, null, RegistroAuditoria.CORRECTO));

            PersistenciaException alModificar = assertThrows(PersistenciaException.class,
                    () -> sql.ejecutar("UPDATE registro_auditoria SET resultado = 'RECHAZADO' "
                            + "WHERE id = ?", id));
            PersistenciaException alBorrar = assertThrows(PersistenciaException.class,
                    () -> sql.ejecutar("DELETE FROM registro_auditoria WHERE id = ?", id));

            assertTrue(alModificar.getCause().getMessage().contains("solo lectura"));
            assertTrue(alBorrar.getCause().getMessage().contains("no se puede borrar"));
            assertEquals(RegistroAuditoria.CORRECTO, dao.buscarPorId(id).orElseThrow().resultado());
        });
    }

    @Test
    void unIdQueNoExisteNoDevuelveNada() {
        assertTrue(dao.buscarPorId(Long.MAX_VALUE).isEmpty());
    }

    /** Ejecuta las comprobaciones en una transacción y la deshace, para no dejar registros. */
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

    /** SQL a mano, para intentar lo que AuditoriaDAO no permite. */
    private static final class SqlDirecto extends DAOBase {
        int ejecutar(String consulta, long id) {
            return ejecutar("ejecutar SQL de prueba", conexion -> {
                try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
                    sentencia.setLong(1, id);
                    return sentencia.executeUpdate();
                }
            });
        }
    }
}
