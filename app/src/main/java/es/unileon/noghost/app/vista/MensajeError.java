package es.unileon.noghost.app.vista;

import es.unileon.noghost.comunes.IntegracionException;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;

/**
 * Lo que se le cuenta al usuario cuando algo falla, sin texto técnico ni trazas.
 *
 * @param tipo cómo se presenta el error
 * @param titulo cabecera del diálogo
 * @param texto explicación para el usuario
 */
public record MensajeError(Tipo tipo, String titulo, String texto) {

    /** Gravedad del error y qué puede hacer el usuario. */
    public enum Tipo { AVISO, REINTENTABLE, ERROR }

    /** Niveles de causas que se revisan como máximo, por si la cadena tiene un ciclo. */
    private static final int MAXIMO_CAUSAS = 20;

    /** Mensaje que corresponde a la primera excepción reconocida en la cadena de causas. */
    public static MensajeError de(Throwable error) {
        Throwable actual = error;
        for (int nivel = 0; actual != null && nivel < MAXIMO_CAUSAS; nivel++) {
            if (actual instanceof ReglaNegocioException) {
                String texto = actual.getMessage();
                if (texto == null || texto.isEmpty()) {
                    texto = "La operación no cumple las reglas del negocio.";
                }
                return new MensajeError(Tipo.AVISO, "No se puede completar la operación", texto);
            }
            if (actual instanceof PersistenciaException) {
                return new MensajeError(Tipo.REINTENTABLE, "Base de datos no disponible",
                        "No se puede conectar con la base de datos. Comprueba que está en marcha "
                        + "(docker compose up -d db) y vuelve a intentarlo.");
            }
            if (actual instanceof IntegracionException) {
                return new MensajeError(Tipo.REINTENTABLE, "Servicio externo no disponible",
                        "Un servicio externo (Telegram, correo o pasarela de pago) no responde. "
                        + "Vuelve a intentarlo en unos minutos.");
            }
            actual = actual.getCause();
        }
        return new MensajeError(Tipo.ERROR, "Error inesperado",
                "Ha ocurrido un error inesperado. "
                + "El detalle se ha guardado en el log de la aplicación.");
    }
}
