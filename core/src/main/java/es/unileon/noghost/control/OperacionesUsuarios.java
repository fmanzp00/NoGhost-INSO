package es.unileon.noghost.control;

import java.util.List;

/**
 * Gestión de usuarios y roles (RF-11, CU-11). La implementan el objeto real
 * ({@link ControladorUsuarios}) y su Proxy ({@link ProxyAdministracion}), así que la vista no
 * sabe cuál de los dos tiene: siempre recibe el Proxy.
 */
public interface OperacionesUsuarios {

    /** Usuarios cuyo nombre, apellidos, teléfono o correo contienen el texto (vacío: todos). */
    List<FichaUsuario> listar(String filtro);

    /** Ficha de un usuario. */
    FichaUsuario detalle(long idUsuario);

    /** Da de alta un usuario con una contraseña provisional y el correo sin verificar. */
    AltaUsuario crear(DatosUsuario datos);

    /** Cambia los datos, el rol o el estado de un usuario. */
    FichaUsuario editar(long idUsuario, DatosUsuario datos);

    /** Da de baja la cuenta. No se borra: su historial (citas, cobros) se conserva. */
    FichaUsuario darDeBaja(long idUsuario);
}
