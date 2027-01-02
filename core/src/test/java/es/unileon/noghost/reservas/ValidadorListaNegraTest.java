package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.usuarios.Cliente;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class ValidadorListaNegraTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2027-01-06T10:00:00Z"), ZoneOffset.UTC);

    private static ReservaBuilder builderPara(long idCliente) {
        Cliente cliente = new Cliente(idCliente, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        return new ReservaBuilder(cliente, Canal.ESCRITORIO, RELOJ);
    }

    @Test
    void clienteEnListaNegraNoPuedeReservarYCortaLaCadena() {
        AtomicBoolean siguienteEjecutado = new AtomicBoolean(false);
        ValidadorListaNegra validador = new ValidadorListaNegra(c -> c.getId() == 3L);
        validador.enlazar(new ValidadorReserva() {
            @Override
            protected void comprobar(ReservaBuilder reserva) {
                siguienteEjecutado.set(true);
            }
        });

        ReglaNegocioException error = assertThrows(
                ReglaNegocioException.class,
                () -> validador.validar(builderPara(3L)));

        assertTrue(error.getMessage().contains("lista negra"));
        assertTrue(!siguienteEjecutado.get());
    }

    @Test
    void clienteSinBloqueoPasaAlSiguienteValidador() {
        AtomicBoolean siguienteEjecutado = new AtomicBoolean(false);
        ValidadorListaNegra validador = new ValidadorListaNegra(c -> false);
        validador.enlazar(new ValidadorReserva() {
            @Override
            protected void comprobar(ReservaBuilder reserva) {
                siguienteEjecutado.set(true);
            }
        });

        assertDoesNotThrow(() -> validador.validar(builderPara(3L)));
        assertTrue(siguienteEjecutado.get());
    }
}
