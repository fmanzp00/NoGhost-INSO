package es.unileon.noghost.usuarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class UsuarioTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 26);

    private static Cliente cliente(String hash, EstadoCuenta estado) {
        return new Cliente(null, "Carlos", "Cliente", "600000003", "c@noghost.local", false,
                hash, estado, HOY, Canal.ESCRITORIO, false);
    }

    @Test
    void comprobarClaveAceptaLaCorrectaYRechazaLaIncorrecta() {
        Cliente cliente = cliente(CifradoClaves.cifrar("Cliente1234!"), EstadoCuenta.ACTIVA);

        assertTrue(cliente.comprobarClave("Cliente1234!"));
        assertFalse(cliente.comprobarClave("cliente1234!"));
    }

    @Test
    void sinContrasenaGuardadaNingunaClaveEsCorrecta() {
        assertFalse(cliente(null, EstadoCuenta.ACTIVA).comprobarClave("loquesea"));
    }

    @Test
    void cambiarClaveGuardaUnHashNuevoYNuncaLaClave() {
        Cliente cliente = cliente(CifradoClaves.cifrar("Vieja1234!"), EstadoCuenta.ACTIVA);
        String hashAnterior = cliente.getHashClave();

        cliente.cambiarClave("Nueva1234!");

        assertNotEquals(hashAnterior, cliente.getHashClave());
        assertFalse(cliente.getHashClave().contains("Nueva1234!"));
        assertTrue(cliente.comprobarClave("Nueva1234!"));
        assertFalse(cliente.comprobarClave("Vieja1234!"));
    }

    @Test
    void cadaTipoDeUsuarioTieneSuRol() {
        Empleado empleado = new Empleado(null, "Eva", "", "600000002", null, false, null,
                EstadoCuenta.ACTIVA, HOY);
        Administrador admin = new Administrador(null, "Ana", "", "600000001", null, false, null,
                EstadoCuenta.ACTIVA, HOY);

        assertEquals(Rol.CLIENTE, cliente(null, EstadoCuenta.ACTIVA).getRol());
        assertEquals(Rol.EMPLEADO, empleado.getRol());
        assertEquals(Rol.ADMINISTRADOR, admin.getRol());
        assertFalse(empleado.esAdministrador());
        assertTrue(admin.esAdministrador());
    }

    @Test
    void soloUnaCuentaActivaPuedeEntrar() {
        assertTrue(cliente(null, EstadoCuenta.ACTIVA).estaActiva());
        assertFalse(cliente(null, EstadoCuenta.INACTIVA).estaActiva());
        assertFalse(cliente(null, EstadoCuenta.BAJA).estaActiva());
    }

    @Test
    void toStringNoMuestraElHashDeLaContrasena() {
        Cliente cliente = cliente(CifradoClaves.cifrar("Cliente1234!"), EstadoCuenta.ACTIVA);

        assertFalse(cliente.toString().contains(cliente.getHashClave()));
    }

    @Test
    void elIdSoloSeAsignaUnaVez() {
        Cliente cliente = cliente(null, EstadoCuenta.ACTIVA);
        cliente.asignarId(7);

        assertEquals(7L, cliente.getId());
        assertThrows(IllegalStateException.class, () -> cliente.asignarId(8));
    }

    @Test
    void faltaElTelefonoNoSeCreaElUsuario() {
        assertThrows(IllegalArgumentException.class, () -> new Empleado(null, "Eva", "", " ",
                null, false, null, EstadoCuenta.ACTIVA, HOY));
    }
}
