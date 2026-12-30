package es.unileon.noghost.mensajeria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoPendiente;
import es.unileon.noghost.reservas.EventoCita;
import es.unileon.noghost.reservas.PublicadorEventos;
import es.unileon.noghost.reservas.TipoEvento;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * RF-22 con el patrón Observer: cuando el local cambia o cancela una cita, {@link AvisadorCliente}
 * recibe el evento y deja el aviso en el panel del cliente (y en Telegram si lo tiene).
 */
class AvisoCambioCitaTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 28, 12, 0);
    private static final Clock RELOJ = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
    private static final Cliente CARLOS = new Cliente(3L, "Carlos", "Cliente", "600000003",
            "cliente@noghost.local", true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1),
            Canal.ESCRITORIO, false);
    private static final Empleado EVA = new Empleado(2L, "Eva", "Empleada", "600000002",
            "empleado@noghost.local", true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));
    private static final Cita CITA = new Cita(10L, "NG-2026-00000010", CARLOS,
            new Servicio(1L, "Corte de pelo", 30, new BigDecimal("15.00"), true), EVA,
            new FranjaHoraria(LocalDateTime.of(2026, 12, 30, 10, 0),
                    LocalDateTime.of(2026, 12, 30, 10, 30)),
            Canal.ESCRITORIO, Dinero.euros("15.00"), null, null, AHORA.minusDays(1),
            EstadoPendiente.getInstancia(), false, false);

    private final List<Notificacion> panel = new ArrayList<>();
    private final CanalConsola telegram = new CanalConsola();
    private final AvisadorCliente avisador = new AvisadorCliente(new NotificacionDAO() {
        @Override
        public void guardar(Notificacion n) {
            panel.add(n);
        }
    }, telegram, AvisadorCliente.SIN_CHATS, id -> Optional.ofNullable(Map.of(10L, CITA).get(id)),
            RELOJ);

    @Test
    void siElLocalCancelaLaCitaElClienteRecibeElAvisoConElMotivo() {
        avisador.actualizar(new EventoCita(TipoEvento.CANCELADA, 10L, CARLOS, true,
                "Eva está enferma"));

        assertEquals(1, panel.size());
        Notificacion aviso = panel.getFirst();
        assertEquals(AvisoCambioCita.TIPO, aviso.getTipo());
        assertEquals(AHORA, aviso.getFechaHora());
        assertEquals("El local ha cancelado tu cita de Corte de pelo del 30/12/2026 a las 10:00 "
                + "(NG-2026-00000010). No se te cobrará nada. Motivo: Eva está enferma",
                aviso.componerTexto());
    }

    @Test
    void siElLocalLaCambiaDeHoraElAvisoDiceLaNuevaHora() {
        avisador.actualizar(new EventoCita(TipoEvento.MOVIDA, 10L, CARLOS, true, null));

        assertEquals("El local ha cambiado la hora de tu cita de Corte de pelo "
                + "(NG-2026-00000010). Ahora es el 30/12/2026 a las 10:00 con Eva.",
                panel.getFirst().componerTexto());
    }

    @Test
    void unaModificacionRemiteAMisCitas() {
        avisador.actualizar(new EventoCita(TipoEvento.MODIFICADA, 10L, CARLOS, true, " "));

        assertTrue(panel.getFirst().componerTexto().endsWith("Mira los detalles en «Mis citas»."));
        assertNull(((AvisoCambioCita) panel.getFirst()).getMotivo());
    }

    @Test
    void siCancelaElPropioClienteNoSeLeAvisa() {
        avisador.actualizar(new EventoCita(TipoEvento.CANCELADA, 10L, CARLOS, false, null));

        assertTrue(panel.isEmpty());
    }

    @Test
    void laCreacionYLaInasistenciaNoSonCambiosDelLocal() {
        avisador.actualizar(new EventoCita(TipoEvento.CREADA, 10L, CARLOS, true, null));
        avisador.actualizar(new EventoCita(TipoEvento.NO_ASISTIDA, 10L, CARLOS, true, null));
        avisador.actualizar(new EventoCita(TipoEvento.PERDONADA, 10L, CARLOS, true, null));

        assertTrue(panel.isEmpty());
    }

    @Test
    void siLaCitaYaNoExisteNoAvisaNiFalla() {
        avisador.actualizar(new EventoCita(TipoEvento.CANCELADA, 99L, CARLOS, true, null));

        assertTrue(panel.isEmpty());
    }

    @Test
    void suscritoAlPublicadorRecibeLaCancelacionSinQueElControladorLoSepa() {
        PublicadorEventos publicador = new PublicadorEventos();
        publicador.suscribir(avisador);

        publicador.notificar(new EventoCita(TipoEvento.CANCELADA, 10L, CARLOS, true, "Cierre"));

        assertEquals(1, panel.size());
    }

    @Test
    void soloSeAvisaDeCancelacionesCambiosDeHoraYModificaciones() {
        assertThrows(IllegalArgumentException.class,
                () -> new AvisoCambioCita(CARLOS, AHORA, CITA, TipoEvento.CREADA, null));
    }
}
