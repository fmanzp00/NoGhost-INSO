package es.unileon.noghost.app.vista;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import es.unileon.noghost.comunes.IntegracionException;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import java.sql.SQLException;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class MensajeErrorTest {

    @Test
    void reglaDeNegocioSeMuestraTalCual() {
        MensajeError mensaje =
                MensajeError.de(new ReglaNegocioException("La cita ya está cancelada."));

        assertEquals(MensajeError.Tipo.AVISO, mensaje.tipo());
        assertEquals("La cita ya está cancelada.", mensaje.texto());
    }

    @Test
    void persistenciaEsReintentableSinDetalleTecnico() {
        MensajeError mensaje = MensajeError.de(new PersistenciaException(
                "Fallo en localhost:3306", new SQLException("Connection refused")));

        assertEquals(MensajeError.Tipo.REINTENTABLE, mensaje.tipo());
        assertFalse(mensaje.texto().contains("localhost"));
        assertFalse(mensaje.texto().contains("Connection refused"));
    }

    @Test
    void integracionEsReintentable() {
        MensajeError mensaje = MensajeError.de(new IntegracionException("Telegram caído"));

        assertEquals(MensajeError.Tipo.REINTENTABLE, mensaje.tipo());
    }

    @Test
    void seReconoceAunqueVengaEnvueltaEnRuntimeException() {
        MensajeError mensaje =
                MensajeError.de(new RuntimeException(new PersistenciaException("x")));

        assertEquals(MensajeError.Tipo.REINTENTABLE, mensaje.tipo());
    }

    @Test
    void nullPointerExceptionEsErrorSinNull() {
        MensajeError mensaje = MensajeError.de(new NullPointerException());

        assertEquals(MensajeError.Tipo.ERROR, mensaje.tipo());
        assertFalse(mensaje.texto().contains("null"));
    }

    @Test
    void cadenaDeCausasConCicloTermina() {
        RuntimeException a = new RuntimeException("a");
        RuntimeException b = new RuntimeException("b");
        a.initCause(b);
        b.initCause(a);

        MensajeError mensaje =
                assertTimeoutPreemptively(Duration.ofSeconds(1), () -> MensajeError.de(a));

        assertEquals(MensajeError.Tipo.ERROR, mensaje.tipo());
    }
}
