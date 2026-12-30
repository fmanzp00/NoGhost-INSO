package es.unileon.noghost.comunes;

import at.favre.lib.crypto.bcrypt.BCrypt;

/**
 * Cifra y comprueba contraseñas con bcrypt (RNF-04).
 *
 * <p>bcrypt añade una «sal» aleatoria a cada contraseña, así que la misma contraseña da un hash
 * distinto cada vez, y es lento a propósito (coste 12, unos 0,2 s) para que probar millones de
 * contraseñas sea inviable. El hash no se puede revertir: para comprobar una contraseña se
 * vuelve a calcular con la sal guardada dentro del propio hash.
 */
public final class CifradoClaves {

    /** Coste de bcrypt: cada punto más duplica el tiempo de cálculo. */
    private static final int COSTE = 12;

    private CifradoClaves() {
    }

    /**
     * Hash bcrypt de la contraseña (60 caracteres, empieza por {@code $2a$}). Es lo único que se
     * guarda en la base de datos.
     */
    public static String cifrar(String clave) {
        if (clave == null || clave.isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía");
        }
        return BCrypt.withDefaults().hashToString(COSTE, clave.toCharArray());
    }

    /** {@code true} si la contraseña corresponde al hash guardado. */
    public static boolean coincide(String clave, String hash) {
        if (clave == null || hash == null) {
            return false;
        }
        return BCrypt.verifyer().verify(clave.toCharArray(), hash).verified;
    }
}
