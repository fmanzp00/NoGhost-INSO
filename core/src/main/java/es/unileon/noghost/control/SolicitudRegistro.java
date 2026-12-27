package es.unileon.noghost.control;

import java.util.Objects;

/**
 * Datos de un alta ya comprobados (CU-06, pasos 1-4), a la espera de que el cliente acepte las
 * condiciones de privacidad (paso 5). Hasta entonces no se guarda nada (CU-06 5a).
 *
 * <p>Nunca lleva la contraseña: solo su hash, calculado al comprobar los datos.
 *
 * @param idFichaLocal id de la ficha creada en el local que se va a completar (CU-06 4c), o
 *                     {@code null} si es una cuenta nueva
 */
public record SolicitudRegistro(String nombre, String apellidos, String telefono, String correo,
        String hashClave, Long idFichaLocal) {

    public SolicitudRegistro {
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(apellidos, "apellidos");
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(correo, "correo");
        Objects.requireNonNull(hashClave, "hashClave");
    }

    /** {@code true} si el alta completa una ficha del local en lugar de crear un cliente. */
    public boolean completaFichaDelLocal() {
        return idFichaLocal != null;
    }

    /** Sin el hash, para que nunca acabe en un log. */
    @Override
    public String toString() {
        return "SolicitudRegistro[" + nombre + " " + apellidos + ", " + telefono + ", " + correo
                + (completaFichaDelLocal() ? ", ficha " + idFichaLocal : "") + "]";
    }
}
