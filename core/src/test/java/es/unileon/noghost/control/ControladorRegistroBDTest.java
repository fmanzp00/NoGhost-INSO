package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.persistencia.ConsentimientoDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Alta de clientes contra la MariaDB local. Todo va dentro de una transacción que se deshace al
 * final, así que no queda ningún cliente, consentimiento ni registro de auditoría de prueba.
 * Si la BD no está o le faltan las tablas, los tests se saltan.
 */
class ControladorRegistroBDTest {

    private static final String CLAVE = "Secreta123";
    private static final String TELEFONO = "699999997";

    private final UsuarioDAO usuarios = new UsuarioDAO();
    private final ConsentimientoDAO consentimientos = new ConsentimientoDAO();
    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final ControladorRegistro controlador = new ControladorRegistro(usuarios,
            consentimientos, sesion, ServicioAuditoria.getInstancia(),
            GestorConexiones.getInstancia()::enTransaccion, Clock.systemDefaultZone(), false);

    @BeforeEach
    void comprobarBD() {
        boolean disponible;
        try {
            consentimientos.haAceptado(0);
            usuarios.buscarPorTelefono(TELEFONO);
            disponible = true;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "BD no disponible en " + usuarios.destino()
                + ": «docker compose down -v && docker compose up -d db»");
    }

    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void elAltaGuardaElClienteYSuConsentimiento() {
        enTransaccionDeshecha(() -> {
            Cliente cliente = controlador.registrar(controlador.comprobar("Prueba", "Registro",
                    TELEFONO, "prueba.registro@correo.es", CLAVE, CLAVE));

            Usuario leido = usuarios.buscarPorTelefono(TELEFONO).orElseThrow();
            assertEquals(cliente.getId(), leido.getId());
            assertFalse(leido.isCorreoVerificado());
            assertTrue(leido.comprobarClave(CLAVE));
            assertTrue(consentimientos.haAceptado(cliente.getId()));
        });
    }

    @Test
    void elAltaDeUnClienteDelLocalCompletaSuFicha() {
        enTransaccionDeshecha(() -> {
            Cliente ficha = new Cliente(null, "Prueba", "Del Local", TELEFONO, null, false, null,
                    EstadoCuenta.ACTIVA, LocalDate.now(), Canal.PRESENCIAL, false);
            usuarios.guardar(ficha);

            Cliente cliente = controlador.registrar(controlador.comprobar("prueba",
                    "del local", TELEFONO, "prueba.local@correo.es", CLAVE, CLAVE));

            assertEquals(ficha.getId(), cliente.getId());
            Usuario leido = usuarios.buscarPorId(ficha.getId()).orElseThrow();
            assertEquals("prueba.local@correo.es", leido.getCorreo());
            assertTrue(leido.comprobarClave(CLAVE));
        });
    }

    /** Ejecuta las comprobaciones en una transacción y la deshace, para no dejar datos. */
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
