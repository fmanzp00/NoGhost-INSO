package es.unileon.noghost.persistencia;

import es.unileon.noghost.comunes.DAOBase;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.negocio.Ausencia;
import es.unileon.noghost.negocio.Pausa;
import es.unileon.noghost.negocio.Turno;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.reservas.FuenteDisponibilidad;
import es.unileon.noghost.usuarios.Administrador;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.Rol;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Lectura en base de datos de turnos, pausas, ausencias, puestos de trabajo (aforo) y profesionales
 * activos para {@link es.unileon.noghost.reservas.GestorDisponibilidad}.
 */
public class DisponibilidadDAO extends DAOBase implements FuenteDisponibilidad {

    private static final String SQL_TURNOS =
            "SELECT id, hora_inicio, hora_fin FROM turno "
            + "WHERE id_empleado = ? AND dia_semana = ? ORDER BY hora_inicio";
    private static final String SQL_PAUSAS =
            "SELECT hora_inicio, hora_fin FROM pausa WHERE id_turno = ? ORDER BY hora_inicio";
    private static final String SQL_AUSENCIAS =
            "SELECT fecha_inicio, fecha_fin, motivo FROM ausencia "
            + "WHERE id_empleado = ? AND fecha_inicio <= ? AND fecha_fin >= ?";
    private static final String SQL_AFORO =
            "SELECT COUNT(*) FROM puesto_trabajo WHERE activo = TRUE";
    private static final String SQL_PROFESIONALES =
            "SELECT id, rol, nombre, apellidos, telefono, correo, correo_verificado, "
            + "hash_clave, estado, fecha_alta FROM usuario "
            + "WHERE rol IN ('EMPLEADO', 'ADMINISTRADOR') AND estado = 'ACTIVA' "
            + "ORDER BY nombre, apellidos";

    private final CitaDAO citaDAO;

    public DisponibilidadDAO() {
        this(new CitaDAO());
    }

    public DisponibilidadDAO(CitaDAO citaDAO) {
        if (citaDAO == null) {
            throw new IllegalArgumentException("CitaDAO no puede ser nulo.");
        }
        this.citaDAO = citaDAO;
    }

    @Override
    public List<Turno> turnosDe(long idEmpleado, DayOfWeek diaSemana) {
        if (diaSemana == null) {
            throw new IllegalArgumentException("El día de la semana es obligatorio.");
        }
        return ejecutar("consultar turnos del profesional", conexion -> {
            List<Turno> turnos = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_TURNOS)) {
                sentencia.setLong(1, idEmpleado);
                sentencia.setInt(2, diaSemana.getValue());
                try (ResultSet filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        long idTurno = filas.getLong("id");
                        List<Pausa> pausas = cargarPausas(conexion, idTurno);
                        turnos.add(new Turno(
                                diaSemana,
                                filas.getTime("hora_inicio").toLocalTime(),
                                filas.getTime("hora_fin").toLocalTime(),
                                pausas));
                    }
                }
            }
            return List.copyOf(turnos);
        });
    }

    @Override
    public List<Ausencia> ausenciasDe(long idEmpleado, LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha es obligatoria.");
        }
        return ejecutar("consultar ausencias del profesional", conexion -> {
            List<Ausencia> ausencias = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_AUSENCIAS)) {
                sentencia.setLong(1, idEmpleado);
                Date sqlFecha = Date.valueOf(fecha);
                sentencia.setDate(2, sqlFecha);
                sentencia.setDate(3, sqlFecha);
                try (ResultSet filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        ausencias.add(new Ausencia(
                                filas.getDate("fecha_inicio").toLocalDate(),
                                filas.getDate("fecha_fin").toLocalDate(),
                                filas.getString("motivo")));
                    }
                }
            }
            return List.copyOf(ausencias);
        });
    }

    @Override
    public List<Cita> citasActivasDelDia(LocalDate fecha) {
        return citaDAO.citasActivasDelDia(fecha);
    }

    @Override
    public int obtenerAforo() {
        return ejecutar("consultar el aforo del establecimiento", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_AFORO);
                 ResultSet filas = sentencia.executeQuery()) {
                return filas.next() ? filas.getInt(1) : 0;
            }
        });
    }

    /** Profesionales activos del local (empleados y administradores) que atienden citas. */
    public List<Empleado> listarProfesionalesActivos() {
        return ejecutar("listar los profesionales activos", conexion -> {
            List<Empleado> profesionales = new ArrayList<>();
            try (PreparedStatement sentencia = conexion.prepareStatement(SQL_PROFESIONALES);
                 ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {
                    profesionales.add(leerProfesional(filas));
                }
            }
            return List.copyOf(profesionales);
        });
    }

    private static List<Pausa> cargarPausas(java.sql.Connection conexion, long idTurno) throws SQLException {
        List<Pausa> pausas = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(SQL_PAUSAS)) {
            sentencia.setLong(1, idTurno);
            try (ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {
                    pausas.add(new Pausa(
                            filas.getTime("hora_inicio").toLocalTime(),
                            filas.getTime("hora_fin").toLocalTime()));
                }
            }
        }
        return pausas;
    }

    private static Empleado leerProfesional(ResultSet fila) throws SQLException {
        Rol rol = Rol.valueOf(fila.getString("rol"));
        Long id = fila.getLong("id");
        String nombre = fila.getString("nombre");
        String apellidos = fila.getString("apellidos");
        String telefono = fila.getString("telefono");
        String correo = fila.getString("correo");
        boolean verificado = fila.getBoolean("correo_verificado");
        String hash = fila.getString("hash_clave");
        EstadoCuenta estado = EstadoCuenta.valueOf(fila.getString("estado"));
        LocalDate alta = fila.getDate("fecha_alta").toLocalDate();
        if (rol == Rol.ADMINISTRADOR) {
            return new Administrador(id, nombre, apellidos, telefono, correo, verificado, hash, estado, alta);
        }
        return new Empleado(id, nombre, apellidos, telefono, correo, verificado, hash, estado, alta);
    }
}
