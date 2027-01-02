package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class ValidadorAntelacionTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private static ReservaBuilder builderConFranja(Clock reloj, FranjaHoraria nuevaFranja) {
        Cliente cliente = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        Empleado empleado = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        Servicio servicio = new Servicio(1L, "Corte", 30, new BigDecimal("15.00"), true);
        return new ReservaBuilder(cliente, Canal.ESCRITORIO, reloj)
                .conServicio(servicio)
                .conProfesional(empleado)
                .enFranja(nuevaFranja);
    }

    @Test
    void rechazaModificacionConMenosDe24Horas() {
        Clock reloj = Clock.fixed(
                LocalDateTime.of(2027, 1, 5, 11, 0).atZone(ZONA).toInstant(), ZONA);
        FranjaHoraria original = new FranjaHoraria(
                LocalDateTime.of(2027, 1, 6, 10, 0),
                LocalDateTime.of(2027, 1, 6, 10, 30)); // faltan 23 h
        FranjaHoraria nueva = new FranjaHoraria(
                LocalDateTime.of(2027, 1, 7, 12, 0),
                LocalDateTime.of(2027, 1, 7, 12, 30));

        ValidadorAntelacion validador = new ValidadorAntelacion(reloj, original);

        ReglaNegocioException error = assertThrows(
                ReglaNegocioException.class,
                () -> validador.validar(builderConFranja(reloj, nueva)));
        assertTrue(error.getMessage().contains("24 horas"));
    }

    @Test
    void permiteModificacionCon24HorasOMas() {
        Instant ahora = LocalDateTime.of(2027, 1, 5, 10, 0).atZone(ZONA).toInstant();
        Clock reloj = Clock.fixed(ahora, ZONA);
        FranjaHoraria original = new FranjaHoraria(
                LocalDateTime.of(2027, 1, 6, 10, 0),
                LocalDateTime.of(2027, 1, 6, 10, 30)); // faltan exactamente 24 h
        FranjaHoraria nueva = new FranjaHoraria(
                LocalDateTime.of(2027, 1, 7, 12, 0),
                LocalDateTime.of(2027, 1, 7, 12, 30));

        ValidadorAntelacion validador = new ValidadorAntelacion(reloj, original);

        assertDoesNotThrow(() -> validador.validar(builderConFranja(reloj, nueva)));
    }

    @Test
    void rechazaMoverCitaAFechaPasada() {
        Clock reloj = Clock.fixed(
                LocalDateTime.of(2027, 1, 5, 9, 0).atZone(ZONA).toInstant(), ZONA);
        FranjaHoraria original = new FranjaHoraria(
                LocalDateTime.of(2027, 1, 6, 10, 0),
                LocalDateTime.of(2027, 1, 6, 10, 30)); // faltan 25 h
        FranjaHoraria pasada = new FranjaHoraria(
                LocalDateTime.of(2027, 1, 5, 8, 0),
                LocalDateTime.of(2027, 1, 5, 8, 30));

        ValidadorAntelacion validador = new ValidadorAntelacion(reloj, original);

        assertThrows(ReglaNegocioException.class,
                () -> validador.validar(builderConFranja(reloj, pasada)));
    }
}
