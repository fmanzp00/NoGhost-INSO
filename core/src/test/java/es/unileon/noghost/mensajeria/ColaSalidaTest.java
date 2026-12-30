package es.unileon.noghost.mensajeria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.usuarios.Cliente;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * La cola de salida: con ella, el aviso de Telegram no sale de la app, se deja en la BD para que
 * el bot lo envíe (patrón outbox).
 */
class ColaSalidaTest {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 28, 12, 0);
    private static final Clock RELOJ = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
    private static final Cliente LUCIA = new Cliente(4L, "Lucía", "Cliente", "600000004", null,
            false, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.TELEGRAM, false);

    private final BDFalsa bd = new BDFalsa();
    private final ColaSalida cola = new ColaSalida(bd, RELOJ);

    @Test
    void dejaElMensajeEnLaColaEnLugarDeEnviarlo() {
        cola.enviar("555001", "Tu cita ha cambiado");

        MensajeSaliente m = bd.cola.getFirst();
        assertEquals(MensajeSaliente.TELEGRAM, m.tipo());
        assertEquals("555001", m.destino());
        assertEquals("Tu cita ha cambiado", m.cuerpo());
        assertEquals(AHORA, m.creadoEn());
        assertNull(m.asunto());
        assertFalse(m.enviado());
        assertTrue(cola.estaDisponible());
    }

    @Test
    void conChatElAvisoVaAlPanelYALaCola() {
        AvisadorCliente avisador = new AvisadorCliente(bd, cola,
                c -> Optional.of("555001"), id -> Optional.empty(), RELOJ);

        avisador.avisar(new MensajePersonalizado(LUCIA, AHORA, "Hola"));

        assertEquals(1, bd.cola.size());
        assertEquals(1, bd.panel.size());
        assertTrue(bd.panel.getFirst().isEnviadaPorTelegram());
    }

    @Test
    void siNoSePuedeEncolarElAvisoQuedaIgualmenteEnElPanel() {
        bd.colaRota = true;
        AvisadorCliente avisador = new AvisadorCliente(bd, cola,
                c -> Optional.of("555001"), id -> Optional.empty(), RELOJ);

        avisador.avisar(new MensajePersonalizado(LUCIA, AHORA, "Hola"));

        assertEquals(1, bd.panel.size());
        assertFalse(bd.panel.getFirst().isEnviadaPorTelegram());
    }

    @Test
    void unMensajeNecesitaTipoConocidoDestinoYTexto() {
        assertThrows(IllegalArgumentException.class,
                () -> new MensajeSaliente(null, "SMS", "555", null, "Hola", AHORA, false));
        assertThrows(IllegalArgumentException.class,
                () -> MensajeSaliente.telegram(" ", "Hola", AHORA));
        assertThrows(IllegalArgumentException.class,
                () -> MensajeSaliente.telegram("555", "", AHORA));
    }

    private static final class BDFalsa extends NotificacionDAO {
        final List<MensajeSaliente> cola = new ArrayList<>();
        final List<Notificacion> panel = new ArrayList<>();
        boolean colaRota;

        @Override
        public long encolar(MensajeSaliente m) {
            if (colaRota) {
                throw new PersistenciaException("La BD no responde (falso)");
            }
            cola.add(m);
            return cola.size();
        }

        @Override
        public void guardar(Notificacion n) {
            panel.add(n);
        }
    }
}
