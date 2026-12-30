package es.unileon.noghost.comunes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CifradoClavesTest {

    @Test
    void laContrasenaNuncaSeGuardaEnClaro() {
        String hash = CifradoClaves.cifrar("Secreta123!");

        assertFalse(hash.contains("Secreta123!"));
        assertTrue(hash.startsWith("$2a$12$"), "Debe ser un hash bcrypt de coste 12: " + hash);
        assertEquals(60, hash.length());
    }

    @Test
    void laMismaContrasenaDaHashesDistintosPorLaSal() {
        assertNotEquals(CifradoClaves.cifrar("Secreta123!"), CifradoClaves.cifrar("Secreta123!"));
    }

    @Test
    void reconoceLaContrasenaCorrectaYRechazaLaIncorrecta() {
        String hash = CifradoClaves.cifrar("Secreta123!");

        assertTrue(CifradoClaves.coincide("Secreta123!", hash));
        assertFalse(CifradoClaves.coincide("secreta123!", hash));
        assertFalse(CifradoClaves.coincide("", hash));
    }

    @Test
    void sinHashOSinContrasenaNuncaCoincide() {
        assertFalse(CifradoClaves.coincide("Secreta123!", null));
        assertFalse(CifradoClaves.coincide(null, CifradoClaves.cifrar("Secreta123!")));
    }

    @Test
    void noAdmiteUnaContrasenaVacia() {
        assertThrows(IllegalArgumentException.class, () -> CifradoClaves.cifrar(""));
        assertThrows(IllegalArgumentException.class, () -> CifradoClaves.cifrar(null));
    }
}
