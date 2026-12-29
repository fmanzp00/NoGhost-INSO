package es.unileon.noghost.mensajeria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.persistencia.NotificacionDAO;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** RF-22: el aviso va siempre al panel y, solo si hay chat vinculado, también a Telegram. */
class AvisadorClienteTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 28, 12, 0);
    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final Clock RELOJ = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
    private static final Function<Long, Optional<Cita>> SIN_CITAS = id -> Optional.empty();
    private static final Cliente CARLOS = cliente(3L, "Carlos");
    private static final Cliente LUCIA = cliente(4L, "Lucía");

    private final PanelEnMemoria panel = new PanelEnMemoria();
    private final CanalConsola telegram = new CanalConsola();
    /** Solo Lucía tiene Telegram vinculado. */
    private final AvisadorCliente avisador = new AvisadorCliente(panel, telegram,
            c -> Optional.ofNullable(Map.of(4L, "555001").get(c.getId())), SIN_CITAS, RELOJ);

    @Test
    void sinChatVinculadoSoloAvisaAlPanel() {
        Notificacion aviso = new MensajePersonalizado(CARLOS, AHORA, "Tu cita ha cambiado");

        avisador.avisar(aviso);

        assertEquals(List.of(aviso), panel.guardados);
        assertTrue(telegram.enviados.isEmpty());
        assertFalse(aviso.isEnviadaPorTelegram());
    }

    @Test
    void conChatVinculadoAvisaATelegramYAlPanel() {
        Notificacion aviso = new MensajePersonalizado(LUCIA, AHORA, "Tu cita ha cambiado");

        avisador.avisar(aviso);

        assertEquals(List.of("555001: Tu cita ha cambiado"), telegram.enviados);
        assertEquals(List.of(aviso), panel.guardados);
        assertTrue(panel.marcaTelegramAlGuardar.getFirst(),
                "el panel guarda ya la marca de enviado por Telegram");
    }

    @Test
    void siTelegramFallaElAvisoQuedaEnElPanel() {
        telegram.falla = true;
        Notificacion aviso = new MensajePersonalizado(LUCIA, AHORA, "Tu cita ha cambiado");

        avisador.avisar(aviso);

        assertEquals(List.of(aviso), panel.guardados);
        assertFalse(aviso.isEnviadaPorTelegram());
    }

    @Test
    void siTelegramNoEstaConfiguradoSoloAvisaAlPanel() {
        telegram.disponible = false;
        Notificacion aviso = new MensajePersonalizado(LUCIA, AHORA, "Tu cita ha cambiado");

        avisador.avisar(aviso);

        assertTrue(telegram.enviados.isEmpty());
        assertEquals(List.of(aviso), panel.guardados);
    }

    @Test
    void unChatEnBlancoCuentaComoSinVincular() {
        AvisadorCliente conChatVacio = new AvisadorCliente(panel, telegram, c -> Optional.of(" "),
                SIN_CITAS, RELOJ);

        conChatVacio.avisar(new MensajePersonalizado(CARLOS, AHORA, "Hola"));

        assertTrue(telegram.enviados.isEmpty());
        assertEquals(1, panel.guardados.size());
    }

    @Test
    void sinVinculacionTodaviaNadieRecibeTelegram() {
        AvisadorCliente sinChats = new AvisadorCliente(panel, telegram, AvisadorCliente.SIN_CHATS,
                SIN_CITAS, RELOJ);

        sinChats.avisar(new MensajePersonalizado(LUCIA, AHORA, "Hola"));

        assertTrue(telegram.enviados.isEmpty());
        assertEquals(1, panel.guardados.size());
    }

    @Test
    void elDecoradorMandaATelegramYLuegoPasaElAvisoAlQueEnvuelve() {
        List<String> orden = new ArrayList<>();
        Notificador base = n -> orden.add("panel");
        Notificador decorado = new DecoradorTelegram(base, (destinatario, texto) ->
                orden.add("telegram"), "555001");

        decorado.enviar(new MensajePersonalizado(LUCIA, AHORA, "Hola"));

        assertEquals(List.of("telegram", "panel"), orden);
    }

    @Test
    void unAvisoNecesitaTextoYUnClienteGuardado() {
        assertThrows(IllegalArgumentException.class,
                () -> new MensajePersonalizado(CARLOS, AHORA, "  "));
        assertThrows(IllegalArgumentException.class,
                () -> new MensajePersonalizado(cliente(null, "Nuevo"), AHORA, "Hola"));
        assertThrows(IllegalArgumentException.class,
                () -> new DecoradorTelegram(n -> { }, telegram, ""));
    }

    @Test
    void elIdSoloSeAsignaUnaVez() {
        Notificacion aviso = new MensajePersonalizado(CARLOS, AHORA, "Hola");
        aviso.asignarId(7);
        assertEquals(7L, aviso.getId());
        assertThrows(IllegalStateException.class, () -> aviso.asignarId(8));
    }

    private static Cliente cliente(Long id, String nombre) {
        return new Cliente(id, nombre, "Cliente", "60000000" + (id == null ? 9 : id), null, false,
                null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.TELEGRAM, false);
    }

    /** El panel sin BD: guarda en una lista y numera los avisos. */
    private static final class PanelEnMemoria extends NotificacionDAO {
        final List<Notificacion> guardados = new ArrayList<>();
        final List<Boolean> marcaTelegramAlGuardar = new ArrayList<>();

        @Override
        public void guardar(Notificacion n) {
            guardados.add(n);
            marcaTelegramAlGuardar.add(n.isEnviadaPorTelegram());
            n.asignarId(guardados.size());
        }
    }
}
