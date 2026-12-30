package es.unileon.noghost.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.Usuario;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Usuarios y permisos contra la MariaDB local (db/init/10-usuarios.sql y 91-usuarios-prueba.sql).
 * Si la BD no está levantada o le faltan esas tablas, los tests se saltan.
 */
class UsuarioDAOTest {

    /** Teléfono del usuario que crea el test; se borra al terminar. */
    private static final String TELEFONO_PRUEBA = "699999999";

    private final UsuarioDAO dao = new UsuarioDAO();

    @BeforeEach
    void necesitaLaBaseDeDatosConUsuarios() {
        boolean disponible;
        try {
            dao.cargarPermisos(Rol.CLIENTE);
            disponible = true;
        } catch (PersistenciaException e) {
            disponible = false;
        }
        assumeTrue(disponible, "BD no disponible o sin las tablas de usuarios en " + dao.destino()
                + ": «docker compose down -v && docker compose up -d db» para recrearla");
    }

    @AfterEach
    void borrarUsuarioDePrueba() {
        new BorradoPrueba().borrarPorTelefono(TELEFONO_PRUEBA);
    }

    @Test
    void cadaRolCargaSusPermisosDeRolPermiso() {
        Set<String> admin = dao.cargarPermisos(Rol.ADMINISTRADOR);
        Set<String> empleado = dao.cargarPermisos(Rol.EMPLEADO);
        Set<String> cliente = dao.cargarPermisos(Rol.CLIENTE);

        assertTrue(admin.contains("USUARIO_GESTIONAR"));
        assertTrue(empleado.contains("AGENDA_VER"));
        assertFalse(empleado.contains("USUARIO_GESTIONAR"));
        assertEquals(Set.of("CATALOGO_VER", "RESERVA_PROPIA"), cliente);
        assertTrue(admin.containsAll(empleado), "El administrador puede todo lo del empleado");
    }

    @Test
    void losUsuariosDePruebaSeLeenConSuClaseYSuContrasena() {
        Usuario admin = dao.buscarPorCorreo("admin@noghost.local").orElseThrow();
        Usuario empleado = dao.buscarPorCorreo("empleado@noghost.local").orElseThrow();
        Usuario cliente = dao.buscarPorTelefono("600000003").orElseThrow();

        assertInstanceOf(Administrador.class, admin);
        assertInstanceOf(Empleado.class, empleado);
        assertInstanceOf(Cliente.class, cliente);
        assertTrue(admin.comprobarClave("Admin1234!"));
        assertFalse(admin.comprobarClave("Empleado1234!"));
    }

    @Test
    void unCorreoQueNoExisteNoDevuelveNada() {
        assertTrue(dao.buscarPorCorreo("nadie@noghost.local").isEmpty());
    }

    @Test
    void guardarInsertaYLuegoActualizaSinGuardarLaClaveEnClaro() {
        Cliente nuevo = new Cliente(null, "Prueba", "DAO", TELEFONO_PRUEBA, null, false,
                CifradoClaves.cifrar("Prueba1234!"), EstadoCuenta.ACTIVA, LocalDate.now(),
                Canal.TELEGRAM, true);

        dao.guardar(nuevo);
        assertNotNull(nuevo.getId());

        Cliente leido = (Cliente) dao.buscarPorId(nuevo.getId()).orElseThrow();
        assertEquals("Prueba DAO", leido.getNombreCompleto());
        assertEquals(Canal.TELEGRAM, leido.getCanalAlta());
        assertTrue(leido.isAvisosHuecos());
        assertFalse(leido.getHashClave().contains("Prueba1234!"));
        assertTrue(leido.comprobarClave("Prueba1234!"));

        leido.setEstado(EstadoCuenta.INACTIVA);
        dao.guardar(leido);
        assertFalse(dao.buscarPorTelefono(TELEFONO_PRUEBA).orElseThrow().estaActiva());
    }

    @Test
    void listarFiltraPorNombreTelefonoOCorreoYSinTextoDevuelveTodos() {
        List<Usuario> todos = dao.listar("");
        List<Usuario> porCorreo = dao.listar("empleado@noghost");
        List<Usuario> porTelefono = dao.listar("600000003");

        assertTrue(todos.size() >= 3);
        assertEquals(1, porCorreo.size());
        assertInstanceOf(Empleado.class, porCorreo.get(0));
        assertTrue(porTelefono.stream().allMatch(u -> u.getTelefono().contains("600000003")));
        assertTrue(dao.listar("no-hay-nadie-asi").isEmpty());
    }

    @Test
    void cuentaLosAdministradoresActivos() {
        int antes = dao.contarAdministradoresActivos();
        Administrador otro = new Administrador(null, "Prueba", "Admin", TELEFONO_PRUEBA, null,
                false, null, EstadoCuenta.ACTIVA, LocalDate.now());
        dao.guardar(otro);

        assertTrue(antes >= 1, "El de los datos de prueba");
        assertEquals(antes + 1, dao.contarAdministradoresActivos());
        otro.setEstado(EstadoCuenta.INACTIVA);
        dao.guardar(otro);
        assertEquals(antes, dao.contarAdministradoresActivos());
    }

    /** Solo para limpiar lo que crea el test (UsuarioDAO aún no tiene borrado). */
    private static final class BorradoPrueba extends DAOBase {
        void borrarPorTelefono(String telefono) {
            try {
                ejecutar("borrar el usuario de prueba", conexion -> {
                    try (PreparedStatement sentencia = conexion.prepareStatement(
                            "DELETE FROM usuario WHERE telefono = ?")) {
                        sentencia.setString(1, telefono);
                        return sentencia.executeUpdate();
                    }
                });
            } catch (PersistenciaException e) {
                // Sin BD no hay nada que borrar.
            }
        }
    }
}
