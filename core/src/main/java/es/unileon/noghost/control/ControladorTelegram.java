package es.unileon.noghost.control;

import es.unileon.noghost.comunes.CifradoClaves;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.persistencia.TelegramVinculacionDAO;
import es.unileon.noghost.persistencia.UsuarioDAO;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.Usuario;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Controlador GRASP de vinculación y desvinculación de clientes en Telegram (RF-18, CU-18).
 *
 * <p>En el bot no existe sesión única global: cada cliente queda identificado por su {@code chatId}
 * vinculado en {@link TelegramVinculacionDAO}.
 */
public class ControladorTelegram {

    private static final Logger LOG = Logger.getLogger(ControladorTelegram.class.getName());

    static final String CREDENCIALES_INCORRECTAS =
            "El correo, el teléfono o la contraseña no son correctos.";
    static final String SOLO_CLIENTES =
            "El bot de Telegram solo está disponible para cuentas de cliente.";
    static final String CUENTA_INACTIVA =
            "Tu cuenta no está activa. Contacta con el establecimiento.";
    static final String NO_VINCULADO =
            "Este chat no tiene ninguna cuenta vinculada.";
    static final String ACCION_VINCULAR = "VINCULAR_TELEGRAM";
    static final String ACCION_DESVINCULAR = "DESVINCULAR_TELEGRAM";

    private static final String HASH_FICTICIO = CifradoClaves.cifrar("usuario-inexistente-telegram");

    private final UsuarioDAO usuarioDAO;
    private final TelegramVinculacionDAO vinculacionDAO;
    private final ServicioAuditoria auditoria;
    private final Clock reloj;

    public ControladorTelegram() {
        this(new UsuarioDAO(), new TelegramVinculacionDAO(),
                ServicioAuditoria.getInstancia(), Clock.systemDefaultZone());
    }

    public ControladorTelegram(
            UsuarioDAO usuarioDAO,
            TelegramVinculacionDAO vinculacionDAO,
            ServicioAuditoria auditoria,
            Clock reloj) {
        this.usuarioDAO = Objects.requireNonNull(usuarioDAO, "usuarioDAO");
        this.vinculacionDAO = Objects.requireNonNull(vinculacionDAO, "vinculacionDAO");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /**
     * Comprueba las credenciales del cliente y vincula su cuenta al chat de Telegram indicado
     * (CU-18, orden {@code /login}).
     */
    public Cliente vincular(String chatId, String identificador, String clave) {
        String chat = validarChat(chatId);
        String idLimpio = identificador == null ? "" : identificador.strip();
        if (idLimpio.isEmpty() || clave == null || clave.isEmpty()) {
            throw new ReglaNegocioException("Uso: /login <correo o teléfono> <contraseña>");
        }

        Optional<Usuario> encontrado = idLimpio.contains("@")
                ? usuarioDAO.buscarPorCorreo(idLimpio)
                : usuarioDAO.buscarPorTelefono(idLimpio.replace(" ", ""));

        if (encontrado.isEmpty()) {
            CifradoClaves.coincide(clave, HASH_FICTICIO);
            auditoria.registrarCambio(null, ACCION_VINCULAR, "usuario:desconocido",
                    null, null, "identificador desconocido", RegistroAuditoria.RECHAZADO);
            throw new ReglaNegocioException(CREDENCIALES_INCORRECTAS);
        }

        Usuario usuario = encontrado.get();
        if (!usuario.comprobarClave(clave)) {
            auditoria.registrarCambio(usuario.getId(), ACCION_VINCULAR, "usuario:" + usuario.getId(),
                    null, null, "contraseña incorrecta", RegistroAuditoria.RECHAZADO);
            throw new ReglaNegocioException(CREDENCIALES_INCORRECTAS);
        }
        if (!(usuario instanceof Cliente cliente)) {
            auditoria.registrarCambio(usuario.getId(), ACCION_VINCULAR, "usuario:" + usuario.getId(),
                    null, null, "rol no cliente", RegistroAuditoria.RECHAZADO);
            throw new ReglaNegocioException(SOLO_CLIENTES);
        }
        if (!cliente.estaActiva()) {
            auditoria.registrarCambio(cliente.getId(), ACCION_VINCULAR, "usuario:" + cliente.getId(),
                    null, null, "cuenta inactiva", RegistroAuditoria.RECHAZADO);
            throw new ReglaNegocioException(CUENTA_INACTIVA);
        }

        vinculacionDAO.vincular(cliente.getId(), chat, LocalDateTime.now(reloj));
        auditoria.registrarCambio(cliente.getId(), ACCION_VINCULAR, "usuario:" + cliente.getId(),
                null, "chat:" + chat, null, RegistroAuditoria.CORRECTO);
        LOG.info(() -> "Chat de Telegram vinculado al usuario " + cliente.getId());
        return cliente;
    }

    /** Desvincula el chat de Telegram indicado (CU-18, orden {@code /desvincular}). */
    public void desvincular(String chatId) {
        String chat = validarChat(chatId);
        Optional<Long> idCliente = vinculacionDAO.buscarIdClientePorChat(chat);
        boolean eliminado = vinculacionDAO.desvincularPorChat(chat);
        if (!eliminado) {
            throw new ReglaNegocioException(NO_VINCULADO);
        }
        long id = idCliente.orElse(0L);
        auditoria.registrarCambio(id > 0 ? id : null, ACCION_DESVINCULAR, "usuario:" + id,
                "chat:" + chat, null, null, RegistroAuditoria.CORRECTO);
        LOG.info(() -> "Chat de Telegram desvinculado del usuario " + id);
    }

    /** Devuelve el cliente activo vinculado a este chat, o vacío si no hay vinculación. */
    public Optional<Cliente> clienteVinculado(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            return Optional.empty();
        }
        return vinculacionDAO.buscarIdClientePorChat(chatId.strip())
                .flatMap(usuarioDAO::buscarPorId)
                .filter(Cliente.class::isInstance)
                .map(Cliente.class::cast);
    }

    private static String validarChat(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            throw new IllegalArgumentException("El identificador de chat es obligatorio.");
        }
        return chatId.strip();
    }
}
