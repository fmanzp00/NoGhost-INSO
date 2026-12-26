package es.unileon.noghost.usuarios;

/**
 * Rol de un usuario (modelo RBAC). Los permisos de cada rol están en la tabla
 * {@code rol_permiso} y se cargan con {@code UsuarioDAO.cargarPermisos(rol)}.
 */
public enum Rol {
    ADMINISTRADOR,
    EMPLEADO,
    CLIENTE
}
