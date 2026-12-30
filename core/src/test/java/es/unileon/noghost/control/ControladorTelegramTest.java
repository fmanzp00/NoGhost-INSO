package es.unileon.noghost.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import es.unileon.noghost.persistencia.TelegramVinculacionDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ControladorTelegramTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2027-01-03T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final String HASH_CARLOS = CifradoClaves.cifrar("Cliente1234!");
    private static final String HASH_EVA = CifradoClaves.cifrar("Empleado1234!");

    private UsuariosEnMemoria usuarios;
    private VinculacionesEnMemoria vinculaciones;
    private AuditoriaDAOEnMemoria auditoriaDao;
    private ControladorTelegram controlador;

    @BeforeEach
    void preparar() {
        usuarios = new UsuariosEnMemoria();
        vinculaciones = new VinculacionesEnMemoria();
        auditoriaDao = new AuditoriaDAOEnMemoria();
        ServicioAuditoria auditoria =
                new ServicioAuditoria(auditoriaDao, SesionUsuario.getInstancia(), RELOJ) { };

        usuarios.guardar(new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, HASH_CARLOS, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false));
        usuarios.guardar(new Empleado(2L, "Eva", "Empleada", "600000002", "empleado@noghost.local",
                true, HASH_EVA, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1)));
        usuarios.guardar(new Cliente(4L, "Luis", "Inactivo", "600000004", "luis@noghost.local",
                true, HASH_CARLOS, EstadoCuenta.INACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false));

        controlador = new ControladorTelegram(usuarios, vinculaciones, auditoria, RELOJ);
    }

    @Test
    void vinculaPorCorreoYDesvinculaAuditandoSinGuardarLaClave() {
        Cliente vinculado = controlador.vincular("chat-100", "cliente@noghost.local", "Cliente1234!");

        assertEquals(3L, vinculado.getId());
        assertEquals(Optional.of("chat-100"), vinculaciones.buscarChatPorCliente(3L));
        assertTrue(controlador.clienteVinculado("chat-100").isPresent());
        RegistroAuditoria alta = auditoriaDao.ultimo();
        assertEquals(ControladorTelegram.ACCION_VINCULAR, alta.tipoAccion());
        assertEquals(RegistroAuditoria.CORRECTO, alta.resultado());
        assertTrue(alta.valorNuevo().contains("chat-100"));

        controlador.desvincular("chat-100");
        assertTrue(controlador.clienteVinculado("chat-100").isEmpty());
        assertEquals(ControladorTelegram.ACCION_DESVINCULAR, auditoriaDao.ultimo().tipoAccion());
    }

    @Test
    void rechazaCredencialesErroneasPersonalOCuentaInactiva() {
        ReglaNegocioException errorClave = assertThrows(ReglaNegocioException.class,
                () -> controlador.vincular("chat-100", "600000003", "incorrecta"));
        assertEquals(ControladorTelegram.CREDENCIALES_INCORRECTAS, errorClave.getMessage());

        ReglaNegocioException errorEmpleado = assertThrows(ReglaNegocioException.class,
                () -> controlador.vincular("chat-100", "empleado@noghost.local", "Empleado1234!"));
        assertEquals(ControladorTelegram.SOLO_CLIENTES, errorEmpleado.getMessage());

        ReglaNegocioException errorInactivo = assertThrows(ReglaNegocioException.class,
                () -> controlador.vincular("chat-100", "luis@noghost.local", "Cliente1234!"));
        assertEquals(ControladorTelegram.CUENTA_INACTIVA, errorInactivo.getMessage());

        assertThrows(ReglaNegocioException.class, () -> controlador.desvincular("chat-sin-vincular"));
    }

    private static final class UsuariosEnMemoria extends UsuarioDAO {
        private final Map<Long, Usuario> porId = new HashMap<>();

        @Override
        public void guardar(Usuario usuario) {
            porId.put(usuario.getId(), usuario);
        }

        @Override
        public Optional<Usuario> buscarPorId(long id) {
            return Optional.ofNullable(porId.get(id));
        }

        @Override
        public Optional<Usuario> buscarPorCorreo(String correo) {
            return porId.values().stream()
                    .filter(u -> correo.equalsIgnoreCase(u.getCorreo()))
                    .findFirst();
        }

        @Override
        public Optional<Usuario> buscarPorTelefono(String telefono) {
            return porId.values().stream()
                    .filter(u -> telefono.equals(u.getTelefono()))
                    .findFirst();
        }
    }

    private static final class VinculacionesEnMemoria extends TelegramVinculacionDAO {
        private final Map<Long, String> clienteAChat = new HashMap<>();
        private final Map<String, Long> chatACliente = new HashMap<>();

        @Override
        public void vincular(long idCliente, String chatId, LocalDateTime cuando) {
            String anteriorChat = clienteAChat.remove(idCliente);
            if (anteriorChat != null) {
                chatACliente.remove(anteriorChat);
            }
            Long anteriorCliente = chatACliente.remove(chatId);
            if (anteriorCliente != null) {
                clienteAChat.remove(anteriorCliente);
            }
            clienteAChat.put(idCliente, chatId);
            chatACliente.put(chatId, idCliente);
        }

        @Override
        public boolean desvincularPorChat(String chatId) {
            Long id = chatACliente.remove(chatId);
            if (id == null) {
                return false;
            }
            clienteAChat.remove(id);
            return true;
        }

        @Override
        public Optional<Long> buscarIdClientePorChat(String chatId) {
            return Optional.ofNullable(chatACliente.get(chatId));
        }

        @Override
        public Optional<String> buscarChatPorCliente(long idCliente) {
            return Optional.ofNullable(clienteAChat.get(idCliente));
        }
    }
}
