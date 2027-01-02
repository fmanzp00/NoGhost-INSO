package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.GestorConexiones;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.EstadoCita;
import es.unileon.noghost.reservas.GestorDisponibilidad;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.Rol;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la tabla {@code cita} con protección transaccional frente a doble reserva (DCD Fig. 9, RNF-07).
 */
public class CitaDAO extends DAOBase {

    private static final String SELECT_BASE = """
            SELECT ci.id, ci.codigo, ci.inicio, ci.fin, ci.estado, ci.canal, ci.precio_aplicado,
                   ci.codigo_promocion, ci.fecha_creacion, ci.avisada_24h, ci.avisada_1h,
                   s.id AS s_id, s.nombre AS s_nombre, s.duracion_min AS s_duracion,
                   s.precio AS s_precio, s.activo AS s_activo,
                   cl.id AS cl_id, cl.nombre AS cl_nombre, cl.apellidos AS cl_apellidos,
                   cl.telefono AS cl_telefono, cl.correo AS cl_correo,
                   cl.correo_verificado AS cl_verificado, cl.hash_clave AS cl_hash,
                   cl.estado AS cl_estado, cl.fecha_alta AS cl_alta,
                   cl.canal_alta AS cl_canal_alta, cl.avisos_huecos AS cl_avisos,
                   pr.id AS pr_id, pr.rol AS pr_rol, pr.nombre AS pr_nombre,
                   pr.apellidos AS pr_apellidos, pr.telefono AS pr_telefono,
                   pr.correo AS pr_correo, pr.correo_verificado AS pr_verificado,
                   pr.hash_clave AS pr_hash, pr.estado AS pr_estado, pr.fecha_alta AS pr_alta,
                   rg.id AS rg_id, rg.rol AS rg_rol, rg.nombre AS rg_nombre,
                   rg.apellidos AS rg_apellidos, rg.telefono AS rg_telefono,
                   rg.correo AS rg_correo, rg.correo_verificado AS rg_verificado,
                   rg.hash_clave AS rg_hash, rg.estado AS rg_estado, rg.fecha_alta AS rg_alta
            FROM cita ci
            JOIN servicio s ON s.id = ci.id_servicio
            JOIN usuario cl ON cl.id = ci.id_cliente
            JOIN usuario pr ON pr.id = ci.id_profesional
            LEFT JOIN usuario rg ON rg.id = ci.id_registrada_por
            """;

    private static final String SQL_POR_ID = SELECT_BASE + " WHERE ci.id = ?";
    private static final String SQL_DE_CLIENTE =
            SELECT_BASE + " WHERE ci.id_cliente = ? ORDER BY ci.inicio ASC, ci.id ASC";
    private static final String SQL_ENTRE_FECHAS =
            SELECT_BASE + " WHERE ci.inicio >= ? AND ci.inicio < ? ORDER BY ci.inicio ASC, ci.id ASC";
    private static final String SQL_ACTIVAS_DIA =
            SELECT_BASE + " WHERE ci.inicio >= ? AND ci.inicio < ? "
            + "AND ci.estado NOT IN ('Cancelada', 'Cancelada sin cargo') ORDER BY ci.inicio ASC";

    private static final String SQL_BLOQUEAR_PUESTOS =
            "SELECT id FROM puesto_trabajo WHERE activo = TRUE FOR UPDATE";
    private static final String SQL_SOLAPADAS_FOR_UPDATE =
            "SELECT id_profesional, inicio, fin FROM cita "
            + "WHERE inicio < ? AND fin > ? "
            + "AND estado NOT IN ('Cancelada', 'Cancelada sin cargo') FOR UPDATE";
    private static final String SQL_SOLAPADAS_EXCLUYENDO_FOR_UPDATE =
            "SELECT id_profesional, inicio, fin FROM cita "
            + "WHERE id <> ? AND inicio < ? AND fin > ? "
            + "AND estado NOT IN ('Cancelada', 'Cancelada sin cargo') FOR UPDATE";

    private static final String SQL_INSERTAR = """
            INSERT INTO cita (
                codigo, id_cliente, id_servicio, id_profesional, id_registrada_por,
                inicio, fin, estado, canal, precio_aplicado, codigo_promocion,
                fecha_creacion, avisada_24h, avisada_1h
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_ACTUALIZAR = """
            UPDATE cita
            SET id_profesional = ?, inicio = ?, fin = ?, estado = ?,
                avisada_24h = ?, avisada_1h = ?
            WHERE id = ?
            """;

    private final GestorConexiones gestorTransacciones;

    public CitaDAO() {
        this.gestorTransacciones = GestorConexiones.getInstancia();
    }

    /**
     * Inserta la cita de forma atómica solo si el profesional sigue libre y no se supera el aforo.
     *
     * @return {@code true} si la cita quedó guardada; {@code false} si otro proceso ocupó la plaza
     */
    public boolean insertarSiHayAforo(Cita cita, int aforo) {
        if (cita == null) {
            throw new IllegalArgumentException("La cita a insertar no puede ser nula.");
        }
        if (aforo <= 0) {
            return false;
        }
        return gestorTransacciones.enTransaccion(() -> ejecutar("registrar una cita comprobando el aforo", conexion -> {
            bloquearCapacidad(conexion);
            if (!quedanPuestosYProfesionalLibre(conexion, cita, aforo)) {
                return false;
            }
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    SQL_INSERTAR, Statement.RETURN_GENERATED_KEYS)) {
                rellenarInsercion(sentencia, cita);
                sentencia.executeUpdate();
                try (ResultSet claves = sentencia.getGeneratedKeys()) {
                    if (claves.next()) {
                        cita.asignarId(claves.getLong(1));
                    }
                }
                return true;
            } catch (SQLException e) {
                if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                    return false;
                }
                throw e;
            }
        }));
    }

    public void actualizar(Cita cita) {
        if (cita == null || cita.getId() == null) {
            throw new IllegalArgumentException("La cita a actualizar debe existir en la base de datos.");
        }
        ejecutar("actualizar una cita", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR)) {
                rellenarActualizacion(sentencia, cita);
                return sentencia.executeUpdate();
            }
        });
    }

    /**
     * Modifica profesional y franja de una cita existente en una única transacción, liberando
     * el hueco antiguo y comprobando que el profesional y el aforo siguen disponibles en el nuevo
     * (RF-35, RNF-07).
     *
     * @return {@code true} si la modificación se guardó; {@code false} si otro proceso ocupó el hueco
     */
    public boolean modificarSiHayAforo(Cita cita, int aforo) {
        if (cita == null || cita.getId() == null) {
            throw new IllegalArgumentException("La cita a modificar debe existir en la base de datos.");
        }
        if (aforo <= 0) {
            return false;
        }
        return gestorTransacciones.enTransaccion(() -> ejecutar("modificar una cita comprobando el aforo", conexion -> {
            bloquearCapacidad(conexion);
            if (!quedanPuestosYProfesionalLibre(conexion, cita, aforo, cita.getId())) {
                return false;
            }
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTUALIZAR)) {
                rellenarActualizacion(sentencia, cita);
                return sentencia.executeUpdate() == 1;
            } catch (SQLException e) {
                if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                    return false;
                }
                throw e;
            }
        }));
    }

    public Optional<Cita> buscar(long id) {
        return ejecutar("buscar una cita por id", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_POR_ID)) {
                sentencia.setLong(1, id);
                try (ResultSet filas = sentencia.executeQuery()) {
                    return filas.next() ? Optional.of(leerCita(filas)) : Optional.empty();
                }
            }
        });
    }

    public List<Cita> deCliente(Cliente cliente) {
        if (cliente == null || cliente.getId() == null) {
            throw new IllegalArgumentException("El cliente debe existir y tener id.");
        }
        return deCliente(cliente.getId());
    }

    public List<Cita> deCliente(long idCliente) {
        return ejecutar("listar las citas de un cliente", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_DE_CLIENTE)) {
                sentencia.setLong(1, idCliente);
                return leerLista(sentencia);
            }
        });
    }

    /** Contrato para la agenda (RF-33): citas entre dos fechas (ambas incluidas), ordenadas por inicio. */
    public List<Cita> citasEntre(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || desde.isAfter(hasta)) {
            throw new IllegalArgumentException("El rango de fechas de consulta no es válido.");
        }
        return ejecutar("consultar las citas de un periodo", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ENTRE_FECHAS)) {
                sentencia.setTimestamp(1, Timestamp.valueOf(desde.atStartOfDay()));
                sentencia.setTimestamp(2, Timestamp.valueOf(hasta.plusDays(1).atStartOfDay()));
                return leerLista(sentencia);
            }
        });
    }

    public List<Cita> citasActivasDelDia(LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha es obligatoria.");
        }
        return ejecutar("consultar las citas activas del día", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_ACTIVAS_DIA)) {
                sentencia.setTimestamp(1, Timestamp.valueOf(fecha.atStartOfDay()));
                sentencia.setTimestamp(2, Timestamp.valueOf(fecha.plusDays(1).atStartOfDay()));
                return leerLista(sentencia);
            }
        });
    }

    private static void bloquearCapacidad(Connection conexion) throws SQLException {
        try (PreparedStatement bloqueo = conexion.prepareStatement(SQL_BLOQUEAR_PUESTOS);
             ResultSet ignorado = bloqueo.executeQuery()) {
            while (ignorado.next()) {
                // Mantiene bloqueadas las filas de puestos activos hasta el commit/rollback.
            }
        }
    }

    private static boolean quedanPuestosYProfesionalLibre(Connection conexion, Cita nueva, int aforo)
            throws SQLException {
        return quedanPuestosYProfesionalLibre(conexion, nueva, aforo, null);
    }

    private static boolean quedanPuestosYProfesionalLibre(
            Connection conexion, Cita nueva, int aforo, Long idCitaExcluida) throws SQLException {
        FranjaHoraria franjaNueva = nueva.getFranja();
        long idProfesional = nueva.getProfesional().getId();
        List<FranjaHoraria> ocupadas = new ArrayList<>();
        String sql = idCitaExcluida == null ? SQL_SOLAPADAS_FOR_UPDATE : SQL_SOLAPADAS_EXCLUYENDO_FOR_UPDATE;
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            int indice = 1;
            if (idCitaExcluida != null) {
                consulta.setLong(indice++, idCitaExcluida);
            }
            consulta.setTimestamp(indice++, Timestamp.valueOf(franjaNueva.fin()));
            consulta.setTimestamp(indice, Timestamp.valueOf(franjaNueva.inicio()));
            try (ResultSet filas = consulta.executeQuery()) {
                while (filas.next()) {
                    if (filas.getLong("id_profesional") == idProfesional) {
                        return false;
                    }
                    LocalDateTime inicio = filas.getTimestamp("inicio").toLocalDateTime();
                    LocalDateTime fin = filas.getTimestamp("fin").toLocalDateTime();
                    ocupadas.add(new FranjaHoraria(inicio, fin));
                }
            }
        }
        return GestorDisponibilidad.cabeEnAforo(franjaNueva, ocupadas, aforo);
    }

    private static void rellenarActualizacion(PreparedStatement sentencia, Cita cita) throws SQLException {
        sentencia.setLong(1, cita.getProfesional().getId());
        sentencia.setTimestamp(2, Timestamp.valueOf(cita.getFranja().inicio()));
        sentencia.setTimestamp(3, Timestamp.valueOf(cita.getFranja().fin()));
        sentencia.setString(4, cita.getEstado().getNombre());
        sentencia.setBoolean(5, cita.isAvisada24h());
        sentencia.setBoolean(6, cita.isAvisada1h());
        sentencia.setLong(7, cita.getId());
    }

    private static void rellenarInsercion(PreparedStatement sentencia, Cita cita) throws SQLException {
        sentencia.setString(1, cita.getCodigo());
        sentencia.setLong(2, cita.getCliente().getId());
        sentencia.setLong(3, cita.getServicio().id());
        sentencia.setLong(4, cita.getProfesional().getId());
        if (cita.getRegistradaPor() == null) {
            sentencia.setNull(5, Types.INTEGER);
        } else {
            sentencia.setLong(5, cita.getRegistradaPor().getId());
        }
        sentencia.setTimestamp(6, Timestamp.valueOf(cita.getFranja().inicio()));
        sentencia.setTimestamp(7, Timestamp.valueOf(cita.getFranja().fin()));
        sentencia.setString(8, cita.getEstado().getNombre());
        sentencia.setString(9, cita.getCanal().name());
        sentencia.setBigDecimal(10, cita.getPrecioAplicado().cantidad());
        if (cita.getCodigoPromocion() == null) {
            sentencia.setNull(11, Types.VARCHAR);
        } else {
            sentencia.setString(11, cita.getCodigoPromocion());
        }
        sentencia.setTimestamp(12, Timestamp.valueOf(cita.getFechaCreacion()));
        sentencia.setBoolean(13, cita.isAvisada24h());
        sentencia.setBoolean(14, cita.isAvisada1h());
    }

    private static List<Cita> leerLista(PreparedStatement sentencia) throws SQLException {
        List<Cita> resultado = new ArrayList<>();
        try (ResultSet filas = sentencia.executeQuery()) {
            while (filas.next()) {
                resultado.add(leerCita(filas));
            }
        }
        return List.copyOf(resultado);
    }

    private static Cita leerCita(ResultSet fila) throws SQLException {
        Servicio servicio = new Servicio(
                fila.getLong("s_id"),
                fila.getString("s_nombre"),
                fila.getInt("s_duracion"),
                fila.getBigDecimal("s_precio"),
                fila.getBoolean("s_activo"));
        String canalAltaTexto = fila.getString("cl_canal_alta");
        Cliente cliente = new Cliente(
                fila.getLong("cl_id"),
                fila.getString("cl_nombre"),
                fila.getString("cl_apellidos"),
                fila.getString("cl_telefono"),
                fila.getString("cl_correo"),
                fila.getBoolean("cl_verificado"),
                fila.getString("cl_hash"),
                EstadoCuenta.valueOf(fila.getString("cl_estado")),
                fila.getDate("cl_alta").toLocalDate(),
                canalAltaTexto == null ? null : Canal.valueOf(canalAltaTexto),
                fila.getBoolean("cl_avisos"));
        Empleado profesional = leerEmpleado(fila, "pr_");
        long idRegistrador = fila.getLong("rg_id");
        Empleado registradaPor = fila.wasNull() ? null : leerEmpleado(fila, "rg_");
        FranjaHoraria franja = new FranjaHoraria(
                fila.getTimestamp("inicio").toLocalDateTime(),
                fila.getTimestamp("fin").toLocalDateTime());

        return new Cita(
                fila.getLong("id"),
                fila.getString("codigo"),
                cliente,
                servicio,
                profesional,
                franja,
                Canal.valueOf(fila.getString("canal")),
                Dinero.euros(fila.getBigDecimal("precio_aplicado")),
                registradaPor,
                fila.getString("codigo_promocion"),
                fila.getTimestamp("fecha_creacion").toLocalDateTime(),
                EstadoCita.desdeNombre(fila.getString("estado")),
                fila.getBoolean("avisada_24h"),
                fila.getBoolean("avisada_1h"));
    }

    private static Empleado leerEmpleado(ResultSet fila, String prefijo) throws SQLException {
        Rol rol = Rol.valueOf(fila.getString(prefijo + "rol"));
        Long id = fila.getLong(prefijo + "id");
        String nombre = fila.getString(prefijo + "nombre");
        String apellidos = fila.getString(prefijo + "apellidos");
        String telefono = fila.getString(prefijo + "telefono");
        String correo = fila.getString(prefijo + "correo");
        boolean verificado = fila.getBoolean(prefijo + "verificado");
        String hash = fila.getString(prefijo + "hash");
        EstadoCuenta estado = EstadoCuenta.valueOf(fila.getString(prefijo + "estado"));
        LocalDate alta = fila.getDate(prefijo + "alta").toLocalDate();
        if (rol == Rol.ADMINISTRADOR) {
            return new Administrador(id, nombre, apellidos, telefono, correo, verificado, hash, estado, alta);
        }
        return new Empleado(id, nombre, apellidos, telefono, correo, verificado, hash, estado, alta);
    }
}
