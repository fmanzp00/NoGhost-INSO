package es.unileon.noghost.antighosting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.Porcentaje;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PoliticaAntiGhostingTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    // Martes 29/12/2026 a las 10:00 en Madrid (09:00Z).
    private static final Clock RELOJ_FIJO =
            Clock.fixed(Instant.parse("2026-12-29T09:00:00Z"), ZONA);

    private final PoliticaAntiGhosting politica = new PoliticaAntiGhosting(RELOJ_FIJO);

    private static Cita citaPara(LocalDateTime inicio, String precio) {
        Cliente cliente = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        Empleado empleado = new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        Servicio servicio = new Servicio(1L, "Corte", 30, new BigDecimal(precio), true);
        return new Cita(
                15L, "NG-2026-00000015", cliente, servicio, empleado,
                new FranjaHoraria(inicio, inicio.plusMinutes(30)),
                Canal.ESCRITORIO, Dinero.euros(precio), null, null,
                LocalDateTime.of(2026, 12, 28, 10, 0),
                EstadoPendiente.getInstancia(), false, false);
    }

    @Test
    void cancelarA25HorasYJustoA24HorasEsGratuito() {
        Cita a25Horas = citaPara(LocalDateTime.of(2026, 12, 30, 11, 0), "20.00");
        Cita a24Horas = citaPara(LocalDateTime.of(2026, 12, 30, 10, 0), "20.00");

        assertEquals(Porcentaje.CERO, politica.porcentajeCancelacion(a25Horas));
        assertEquals(Dinero.CERO, politica.estimarCosteCancelacion(a25Horas));
        assertTrue(politica.calcularCancelacion(a25Horas, null).isEmpty());

        assertEquals(Porcentaje.CERO, politica.porcentajeCancelacion(a24Horas));
        assertTrue(politica.calcularCancelacion(a24Horas, null).isEmpty());
    }

    @Test
    void cancelarA23HorasAplica50PorCiento() {
        Cita a23Horas = citaPara(LocalDateTime.of(2026, 12, 30, 9, 0), "25.00");

        assertEquals(Porcentaje.de(50), politica.porcentajeCancelacion(a23Horas));
        assertEquals(Dinero.euros("12.50"), politica.estimarCosteCancelacion(a23Horas));

        Optional<Penalizacion> resultado = politica.calcularCancelacion(a23Horas, "Imprevisto");
        assertTrue(resultado.isPresent());
        Penalizacion p = resultado.get();
        assertEquals(TipoPenalizacion.CANCELACION_TARDIA, p.getTipo());
        assertEquals(Porcentaje.de(50), p.getPorcentaje());
        assertEquals(Dinero.euros("12.50"), p.getImporteDinero());
        assertEquals(EstadoPenalizacion.PENDIENTE, p.getEstado());
        assertFalse(p.estaCobrada());
        assertEquals(15L, p.getIdCita());
        assertEquals(3L, p.getIdCliente());
    }

    @Test
    void inasistenciaAplica75PorCiento() {
        Cita cita = citaPara(LocalDateTime.of(2026, 12, 29, 9, 30), "20.00");

        Optional<Penalizacion> resultado = politica.calcularInasistencia(cita, "No acudió");
        assertTrue(resultado.isPresent());
        Penalizacion p = resultado.get();
        assertEquals(TipoPenalizacion.INASISTENCIA, p.getTipo());
        assertEquals(Porcentaje.de(75), p.getPorcentaje());
        assertEquals(Dinero.euros("15.00"), p.getImporteDinero());
        assertEquals(EstadoPenalizacion.PENDIENTE, p.getEstado());
        assertEquals("No acudió", p.getMotivo());
    }
}
