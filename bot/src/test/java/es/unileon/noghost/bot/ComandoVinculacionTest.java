package es.unileon.noghost.bot;

import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.control.ControladorTelegram;
import es.unileon.noghost.persistencia.AuditoriaDAO;
import es.unileon.noghost.persistencia.TelegramVinculacionDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Cliente;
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

class ComandoVinculacionTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2027-01-03T10:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final String HASH = CifradoClaves.cifrar("Cliente1234!");

    private DespachadorBot despachador;

    @BeforeEach
    void preparar() {
        Cliente carlos = new Cliente(3L, "Carlos", "Cliente", "600000003", "cliente@noghost.local",
                true, HASH, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1), Canal.ESCRITORIO, false);
        UsuarioDAO usuarioDAO = new UsuarioDAO() {
            @Override
            public Optional<Usuario> buscarPorCorreo(String correo) {
                return "cliente@noghost.local".equalsIgnoreCase(correo) ? Optional.of(carlos) : Optional.empty();
            }

            @Override
            public Optional<Usuario> buscarPorId(long id) {
                return id == 3L ? Optional.of(carlos) : Optional.empty();
            }
        };
        Map<String, Long> porChat = new HashMap<>();
        TelegramVinculacionDAO vinculacionDAO = new TelegramVinculacionDAO() {
            @Override
            public void vincular(long idCliente, String chatId, LocalDateTime cuando) {
                porChat.put(chatId, idCliente);
            }

            @Override
            public boolean desvincularPorChat(String chatId) {
                return porChat.remove(chatId) != null;
            }

            @Override
            public Optional<Long> buscarIdClientePorChat(String chatId) {
                return Optional.ofNullable(porChat.get(chatId));
            }
        };
        AuditoriaDAO auditoriaNoOp = new AuditoriaDAO() {
            @Override
            public long insertar(RegistroAuditoria r) {
                return 1L;
            }
        };
        ServicioAuditoria auditoria = new ServicioAuditoria(
                auditoriaNoOp, SesionUsuario.getInstancia(), RELOJ) { };
        ControladorTelegram controlador =
                new ControladorTelegram(usuarioDAO, vinculacionDAO, auditoria, RELOJ);

        despachador = new DespachadorBot()
                .registrar("/login", new ComandoLogin(controlador))
                .registrar("/desvincular", new ComandoDesvincular(controlador));
    }

    @Test
    void loginSinParametrosExplicaElUsoYConCredencialesVinculaYDesvincula() {
        String sinArgumentos = despachador.despachar("chat-1", "/login");
        assertTrue(sinArgumentos.contains("Uso: /login"));

        String ok = despachador.despachar("chat-1", "/login cliente@noghost.local Cliente1234!");
        assertTrue(ok.contains("Carlos"));

        String desvinculado = despachador.despachar("chat-1", "/desvincular");
        assertTrue(desvinculado.contains("desvinculada"));

        String yaDesvinculado = despachador.despachar("chat-1", "/desvincular");
        assertTrue(yaDesvinculado.contains("ninguna cuenta vinculada"));
    }
}
