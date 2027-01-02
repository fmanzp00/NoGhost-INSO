package es.unileon.noghost.antighosting;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.reservas.ReservaBuilder;
import es.unileon.noghost.reservas.ValidadorListaNegra;
import es.unileon.noghost.usuarios.Cliente;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class GestorListaNegraTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private static Clock relojVariable(AtomicReference<Instant> instante) {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZONA;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return instante.get();
            }
        };
    }

    @Test
    void clienteEnListaNegraNoPuedeReservarYAlVencerElBloqueoSeLevantaSolo() {
        AtomicReference<Instant> ahora = new AtomicReference<>(
                LocalDateTime.of(2027, 1, 6, 10, 0).atZone(ZONA).toInstant());
        Clock reloj = relojVariable(ahora);

        List<Bloqueo> almacen = new ArrayList<>();
        AtomicLong secuencia = new AtomicLong(1);
        GestorListaNegra gestor = new GestorListaNegra(
                bloqueo -> {
                    bloqueo.asignarId(secuencia.getAndIncrement());
                    almacen.add(bloqueo);
                },
                (idCliente, fecha) -> almacen.stream()
                        .anyMatch(b -> b.getIdCliente() == idCliente && b.estaVigente(fecha)),
                fecha -> almacen.stream()
                        .filter(b -> b.estaVencido(fecha))
                        .toList(),
                (idBloqueo, fecha) -> almacen.stream()
                        .filter(b -> idBloqueo.equals(b.getId()) && b.isActivo())
                        .findFirst()
                        .isPresent(),
                reloj);

        LocalDateTime finBloqueo = LocalDateTime.of(2027, 1, 13, 10, 0);
        Bloqueo temporal = gestor.bloquearCliente(3L, "Tres inasistencias", finBloqueo);
        Bloqueo indefinido = gestor.bloquearCliente(4L, "Incidencia grave", null);

        Cliente clienteBloqueado = new Cliente(3L, "Carlos", "Cliente", "600000003", "carlos@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        ValidadorListaNegra validador = new ValidadorListaNegra(c -> gestor.estaBloqueado(c.getId()));

        // Mientras el bloqueo está vigente, no puede reservar ni duplicar bloqueo
        assertThrows(ReglaNegocioException.class,
                () -> validador.validar(new ReservaBuilder(clienteBloqueado, Canal.ESCRITORIO, reloj)));
        assertThrows(ReglaNegocioException.class,
                () -> gestor.bloquearCliente(3L, "Duplicado", finBloqueo.plusDays(1)));
        assertEquals(0, gestor.levantarBloqueosVencidos());

        // Avanzamos el reloj al vencimiento del bloqueo temporal
        ahora.set(finBloqueo.atZone(ZONA).toInstant());

        int levantados = gestor.levantarBloqueosVencidos();

        assertEquals(1, levantados);
        assertFalse(temporal.isActivo());
        assertTrue(indefinido.isActivo());
        assertFalse(gestor.estaBloqueado(3L));
        assertTrue(gestor.estaBloqueado(4L));
        assertDoesNotThrow(
                () -> validador.validar(new ReservaBuilder(clienteBloqueado, Canal.ESCRITORIO, reloj)));
    }
}
