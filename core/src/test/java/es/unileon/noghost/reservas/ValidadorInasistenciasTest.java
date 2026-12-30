package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Eslabón de inasistencias de la cadena de validación (RF-42). */
class ValidadorInasistenciasTest {

    private final Cliente carlos = new Cliente(3L, "Carlos", "Cliente", "600000003", null, false,
            null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.TELEGRAM, false);

    @Test
    void conMenosDeTresFaltasDejaPasar() {
        ValidadorInasistencias validador = new ValidadorInasistencias(c -> 2);

        assertDoesNotThrow(() -> validador.validar(new ReservaBuilder(carlos, Canal.TELEGRAM)));
    }

    @Test
    void conTresFaltasCortaLaCadenaPorCualquierCanal() {
        boolean[] siguienteLlamado = {false};
        ValidadorInasistencias validador = new ValidadorInasistencias(c -> 3);
        validador.enlazar(new ValidadorReserva() {
            @Override
            protected void comprobar(ReservaBuilder reserva) {
                siguienteLlamado[0] = true;
            }
        });

        for (Canal canal : List.of(Canal.TELEGRAM, Canal.ESCRITORIO, Canal.PRESENCIAL)) {
            ClienteBloqueadoException error = assertThrows(ClienteBloqueadoException.class,
                    () -> validador.validar(new ReservaBuilder(carlos, canal)));
            assertEquals(3, error.getInasistencias());
        }
        assertFalse(siguienteLlamado[0]);
    }

    @Test
    void cuentaSoloLasCitasNoAsistidas() {
        Cita noAsistida = cita(EstadoNoAsistido.getInstancia());
        Cita pendiente = cita(EstadoPendiente.getInstancia());

        int faltas = ValidadorInasistencias.contandoEn(c -> List.of(noAsistida, pendiente,
                noAsistida)).applyAsInt(carlos);

        assertEquals(2, faltas);
    }

    private Cita cita(EstadoCita estado) {
        Servicio corte = new Servicio(1L, "Corte", 30, new BigDecimal("15.00"), true);
        Empleado eva = new Empleado(2L, "Eva", "Empleada", "600000002", null, false, null,
                EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
        return new Cita(1L, "NG-PRUEBA", carlos, corte, eva,
                FranjaHoraria.desdeDuracion(LocalDateTime.of(2026, 12, 1, 10, 0), 30),
                Canal.TELEGRAM, Dinero.euros("15.00"), null, null,
                LocalDateTime.of(2026, 11, 20, 10, 0), estado, false, false);
    }
}
