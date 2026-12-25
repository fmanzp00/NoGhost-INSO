package es.unileon.noghost.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lee la configuración de NoGhost (base de datos, token del bot, PAYMENT_MODE...).
 *
 * <p>Orden de prioridad: primero las variables de entorno (así funciona en Docker, donde
 * docker compose las inyecta) y, si no están, el fichero {@code .env} del proyecto (así
 * funciona en el equipo de cada uno al lanzar la app con Maven o desde el IDE).
 */
public final class Configuracion {

    /** Nombre del fichero de configuración local (no versionado). */
    public static final String FICHERO_ENV = ".env";

    /** Cuántas carpetas hacia arriba se busca el .env (p. ej. desde app/ hasta la raíz). */
    private static final int NIVELES_BUSQUEDA = 3;

    private final Map<String, String> entorno;
    private final Map<String, String> fichero;

    Configuracion(Map<String, String> entorno, Map<String, String> fichero) {
        this.entorno = Map.copyOf(entorno);
        this.fichero = Map.copyOf(fichero);
    }

    /**
     * Carga la configuración a partir de las variables de entorno y del primer {@code .env}
     * que encuentre en la carpeta actual o en las superiores.
     */
    public static Configuracion cargar() {
        Map<String, String> valoresFichero = Map.of();
        Path env = buscarFicheroEnv(Path.of("").toAbsolutePath());
        if (env != null) {
            valoresFichero = leerFichero(env);
        }
        return new Configuracion(System.getenv(), valoresFichero);
    }

    /**
     * Valor de una clave, o {@code null} si no está definida o está vacía.
     */
    public String get(String clave) {
        String valor = entorno.get(clave);
        if (valor == null || valor.isBlank()) {
            valor = fichero.get(clave);
        }
        return (valor == null || valor.isBlank()) ? null : valor;
    }

    /**
     * Valor de una clave, o {@code porDefecto} si no está definida o está vacía.
     */
    public String get(String clave, String porDefecto) {
        String valor = get(clave);
        return valor != null ? valor : porDefecto;
    }

    static Path buscarFicheroEnv(Path desde) {
        Path carpeta = desde;
        for (int i = 0; i <= NIVELES_BUSQUEDA && carpeta != null; i++) {
            Path candidato = carpeta.resolve(FICHERO_ENV);
            if (Files.isRegularFile(candidato)) {
                return candidato;
            }
            carpeta = carpeta.getParent();
        }
        return null;
    }

    static Map<String, String> leerFichero(Path ruta) {
        try {
            return parsear(Files.readAllLines(ruta, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + ruta, e);
        }
    }

    /**
     * Interpreta líneas con formato {@code CLAVE=valor}. Ignora líneas vacías y comentarios
     * ({@code #}), admite el prefijo {@code export} y quita comillas alrededor del valor.
     */
    static Map<String, String> parsear(List<String> lineas) {
        Map<String, String> valores = new HashMap<>();
        for (String linea : lineas) {
            String texto = linea.strip();
            if (texto.isEmpty() || texto.startsWith("#")) {
                continue;
            }
            if (texto.startsWith("export ")) {
                texto = texto.substring("export ".length()).strip();
            }
            int igual = texto.indexOf('=');
            if (igual <= 0) {
                continue;
            }
            String clave = texto.substring(0, igual).strip();
            String valor = quitarComillas(texto.substring(igual + 1).strip());
            valores.put(clave, valor);
        }
        return valores;
    }

    private static String quitarComillas(String valor) {
        if (valor.length() >= 2) {
            char primero = valor.charAt(0);
            char ultimo = valor.charAt(valor.length() - 1);
            if ((primero == '"' || primero == '\'') && primero == ultimo) {
                return valor.substring(1, valor.length() - 1);
            }
        }
        return valor;
    }
}
