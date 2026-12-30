package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ConsentimientoRGPD;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Consentimientos contra la MariaDB local (db/init/11-privacidad.sql). Crea un cliente de prueba
 * y lo borra al terminar. Si la BD no está o le falta la tabla, los tests se saltan.
 */
class ConsentimientoDAOTest {

    private static final String TELEFONO_PRUEBA = "699999998";

    private final ConsentimientoDAO dao = new ConsentimientoDAO();
    private final UsuarioDAO usuarios = new UsuarioDAO();
    private Cliente cliente;

    @BeforeEach
    void crearClienteDePrueba() {
        boolean disponible;
        try {
            dao.haAceptado(0);
            disponible = true;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "BD no disponible o sin la tabla consentimiento_rgpd en "
                + dao.destino() + ": «docker compose down -v && docker compose up -d db»");

        cliente = new Cliente(null, "Prueba", "Privacidad", TELEFONO_PRUEBA, null, false, null,
                EstadoCuenta.ACTIVA, LocalDate.now(), Canal.ESCRITORIO, false);
        usuarios.guardar(cliente);
    }

    @AfterEach
    void borrarClienteDePrueba() {
        new BorradoPrueba().borrar(TELEFONO_PRUEBA);
    }

    @Test
    void unClienteNuevoNoHaAceptadoNada() {
        assertFalse(dao.haAceptado(cliente.getId()));
    }

    @Test
    void trasGuardarElConsentimientoConstaComoAceptado() {
        dao.guardar(cliente.getId(),
                new ConsentimientoRGPD(LocalDateTime.now(), Canal.ESCRITORIO, false));

        assertTrue(dao.haAceptado(cliente.getId()));
    }

    /** Borra el cliente de prueba y sus consentimientos. */
    private static final class BorradoPrueba extends DAOBase {
        void borrar(String telefono) {
            try {
                ejecutar("borrar el cliente de prueba", conexion -> {
                    try (PreparedStatement consentimientos = conexion.prepareStatement(
                            "DELETE c FROM consentimiento_rgpd c JOIN usuario u "
                            + "ON u.id = c.usuario_id WHERE u.telefono = ?");
                            PreparedStatement usuario = conexion.prepareStatement(
                                    "DELETE FROM usuario WHERE telefono = ?")) {
                        consentimientos.setString(1, telefono);
                        consentimientos.executeUpdate();
                        usuario.setString(1, telefono);
                        return usuario.executeUpdate();
                    }
                });
            } catch (PersistenciaException e) {
                // Sin BD no hay nada que borrar.
            }
        }
    }
}
