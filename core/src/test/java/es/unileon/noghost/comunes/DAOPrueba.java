package es.unileon.noghost.comunes;

import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** DAO mínimo para probar {@link DAOBase} y las transacciones sobre la tabla servicio. */
class DAOPrueba extends DAOBase {

    DAOPrueba(GestorConexiones gestor) {
        super(gestor);
    }

    int contarConPrefijo(String prefijo) {
        return ejecutar("contar servicios de prueba", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "SELECT COUNT(*) FROM servicio WHERE nombre LIKE ?")) {
                sentencia.setString(1, prefijo + "%");
                try (ResultSet filas = sentencia.executeQuery()) {
                    filas.next();
                    return filas.getInt(1);
                }
            }
        });
    }

    void insertar(String nombre) {
        ejecutar("insertar un servicio de prueba", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "INSERT INTO servicio (nombre, duracion_min, precio) VALUES (?, 30, 10.00)")) {
                sentencia.setString(1, nombre);
                return sentencia.executeUpdate();
            }
        });
    }

    void borrarConPrefijo(String prefijo) {
        ejecutar("borrar servicios de prueba", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "DELETE FROM servicio WHERE nombre LIKE ?")) {
                sentencia.setString(1, prefijo + "%");
                return sentencia.executeUpdate();
            }
        });
    }

    void consultarTablaQueNoExiste() {
        ejecutar("consultar una tabla que no existe", conexion -> {
            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "SELECT * FROM tabla_que_no_existe");
                 ResultSet filas = sentencia.executeQuery()) {
                return filas.next();
            }
        });
    }
}
