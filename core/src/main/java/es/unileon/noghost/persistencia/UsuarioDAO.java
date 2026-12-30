package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.Rol;
import es.unileon.noghost.usuarios.Usuario;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Acceso a la tabla {@code usuario} y a los permisos de cada rol ({@code rol_permiso}).
 *
 * <p>Los tres tipos de usuario están en la misma tabla; la columna {@code rol} decide qué
 * clase se crea al leer una fila ({@link Cliente}, {@link Empleado} o {@link Administrador}).
 */
public class UsuarioDAO extends DAOBase {

    private static final String COLUMNAS =
            "id, rol, nombre, apellidos, telefono, correo, correo_verificado, hash_clave, "
            + "estado, fecha_alta, canal_alta, avisos_huecos";

    private static final String SQL_POR_CORREO =
            "SELECT " + COLUMNAS + " FROM usuario WHERE correo = ?";
    private static final String SQL_POR_TELEFONO =
            "SELECT " + COLUMNAS + " FROM usuario WHERE telefono = ?";
    private static final String SQL_POR_ID =
            "SELECT " + COLUMNAS + " FROM usuario WHERE id = ?";
    private static final String SQL_INSERTAR =
            "INSERT INTO usuario (rol, nombre, apellidos, telefono, correo, correo_verificado, "
            + "hash_clave, estado, fecha_alta, canal_alta, avisos_huecos) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_ACTUALIZAR =
            "UPDATE usuario SET rol = ?, nombre = ?, apellidos = ?, telefono = ?, correo = ?, "
            + "correo_verificado = ?, hash_clave = ?, estado = ?, fecha_alta = ?, "
            + "canal_alta = ?, avisos_huecos = ? WHERE id = ?";
    private static final String SQL_LISTAR =
            "SELECT " + COLUMNAS + " FROM usuario WHERE ? = '' OR nombre LIKE ? "
            + "OR apellidos LIKE ? OR telefono LIKE ? OR correo LIKE ? "
            + "ORDER BY estado = 'BAJA', apellidos, nombre, id";
    private static final String SQL_ADMINISTRADORES_ACTIVOS =
            "SELECT COUNT(*) FROM usuario WHERE rol = 'ADMINISTRADOR' AND estado = 'ACTIVA'";
    private static final String SQL_PERMISOS =
            "SELECT permiso FROM rol_permiso WHERE rol = ? ORDER BY permiso";

    /** Usuario con ese correo, si existe. */
    public Optional<Usuario> buscarPorCorreo(String correo) {
        return buscarUno("buscar un usuario por correo", SQL_POR_CORREO, correo);
    }

    /** Usuario con ese teléfono, si existe. */
    public Optional<Usuario> buscarPorTelefono(String telefono) {
        return buscarUno("buscar un usuario por teléfono", SQL_POR_TELEFONO, telefono);
    }

    /** Usuario con ese id, si existe. */
    public Optional<Usuario> buscarPorId(long id) {
        return buscarUno("buscar un usuario por id", SQL_POR_ID, id);
    }

    /**
     * Guarda el usuario: lo inserta si es nuevo (y le asigna el id generado) o lo actualiza si
     * ya tiene id.
     */
    public void guardar(Usuario usuario) {
        if (usuario.getId() == null) {
            long id = ejecutar("dar de alta un usuario", conexion -> {
                try (PreparedStatement sentencia = conexion.prepareStatement(
                        SQL_INSERTAR, Statement.RETURN_GENERATED_KEYS)) {
                    rellenar(sentencia, usuario);
                    sentencia.executeUpdate();
                    try (ResultSet claves = sentencia.getGeneratedKeys()) {
                        claves.next();
                        return claves.getLong(1);
                    }
                }
            });
            usuario.asignarId(id);
        } else {
            ejecutar("actualizar un usuario", conexion -> {
                try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR)) {
                    int ultimo = rellenar(sentencia, usuario);
                    sentencia.setLong(ultimo + 1, usuario.getId());
                    return sentencia.executeUpdate();
                }
            });
        }
    }

    /**
     * RF-11: todos los usuarios cuyo nombre, apellidos, teléfono o correo contienen el texto
     * (sin texto, todos). Las bajas salen al final.
     */
    public List<Usuario> listar(String texto) {
        String filtro = texto == null ? "" : texto.strip();
        String patron = "%" + filtro + "%";
        return ejecutar("listar los usuarios", conexion -> {
            List<Usuario> usuarios = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_LISTAR)) {
                sentencia.setString(1, filtro);
                for (int i = 2; i <= 5; i++) {
                    sentencia.setString(i, patron);
                }
                try (ResultSet filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        usuarios.add(leer(filas));
                    }
                }
            }
            return usuarios;
        });
    }

    /** RF-11: cuántos administradores con la cuenta activa hay. */
    public int contarAdministradoresActivos() {
        return ejecutar("contar los administradores activos", conexion -> {
            try (PreparedStatement sentencia =
                            conexion.prepareStatement(SQL_ADMINISTRADORES_ACTIVOS);
                    ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                return fila.getInt(1);
            }
        });
    }

    /** Códigos de los permisos del rol (tabla {@code rol_permiso}), en orden alfabético. */
    public Set<String> cargarPermisos(Rol rol) {
        return ejecutar("cargar los permisos de un rol", conexion -> {
            Set<String> permisos = new LinkedHashSet<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_PERMISOS)) {
                sentencia.setString(1, rol.name());
                try (ResultSet filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        permisos.add(filas.getString("permiso"));
                    }
                }
            }
            return permisos;
        });
    }

    private Optional<Usuario> buscarUno(String descripcion, String sql, Object valor) {
        return ejecutar(descripcion, conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
                sentencia.setObject(1, valor);
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(leer(filas)) : Optional.empty();
                }
            }
        });
    }

    /** Rellena los 11 parámetros comunes de INSERT y UPDATE; devuelve el último índice usado. */
    private static int rellenar(PreparedStatement sentencia, Usuario usuario)
            throws SQLException {
        sentencia.setString(1, usuario.getRol().name());
        sentencia.setString(2, usuario.getNombre());
        sentencia.setString(3, usuario.getApellidos());
        sentencia.setString(4, usuario.getTelefono());
        sentencia.setString(5, usuario.getCorreo());
        sentencia.setBoolean(6, usuario.isCorreoVerificado());
        sentencia.setString(7, usuario.getHashClave());
        sentencia.setString(8, usuario.getEstado().name());
        sentencia.setDate(9, Date.valueOf(usuario.getFechaAlta()));
        if (usuario instanceof Cliente cliente) {
            if (cliente.getCanalAlta() == null) {
                sentencia.setNull(10, Types.VARCHAR);
            } else {
                sentencia.setString(10, cliente.getCanalAlta().name());
            }
            sentencia.setBoolean(11, cliente.isAvisosHuecos());
        } else {
            sentencia.setNull(10, Types.VARCHAR);
            sentencia.setBoolean(11, false);
        }
        return 11;
    }

    /** Crea el objeto de la clase que corresponde al rol de la fila. */
    private static Usuario leer(ResultSet fila) throws SQLException {
        Long id = fila.getLong("id");
        String nombre = fila.getString("nombre");
        String apellidos = fila.getString("apellidos");
        String telefono = fila.getString("telefono");
        String correo = fila.getString("correo");
        boolean verificado = fila.getBoolean("correo_verificado");
        String hash = fila.getString("hash_clave");
        EstadoCuenta estado = EstadoCuenta.valueOf(fila.getString("estado"));
        LocalDate alta = fila.getDate("fecha_alta").toLocalDate();

        return switch (Rol.valueOf(fila.getString("rol"))) {
            case ADMINISTRADOR -> new Administrador(
                    id, nombre, apellidos, telefono, correo, verificado, hash, estado, alta);
            case EMPLEADO -> new Empleado(
                    id, nombre, apellidos, telefono, correo, verificado, hash, estado, alta);
            case CLIENTE -> {
                String canal = fila.getString("canal_alta");
                yield new Cliente(id, nombre, apellidos, telefono, correo, verificado, hash,
                        estado, alta, canal == null ? null : Canal.valueOf(canal),
                        fila.getBoolean("avisos_huecos"));
            }
        };
    }
}
