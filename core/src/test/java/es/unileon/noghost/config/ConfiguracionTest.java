package es.unileon.noghost.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfiguracionTest {

    @Test
    void parseaClavesIgnorandoComentariosYComillas() {
        Map<String, String> valores = Configuracion.parsear(List.of(
                "# comentario",
                "",
                "DB_HOST=localhost",
                "export DB_PORT = 3306",
                "DB_PASSWORD=\"con espacios\"",
                "linea sin igual",
                "TELEGRAM_BOT_TOKEN="));

        assertEquals("localhost", valores.get("DB_HOST"));
        assertEquals("3306", valores.get("DB_PORT"));
        assertEquals("con espacios", valores.get("DB_PASSWORD"));
        assertEquals("", valores.get("TELEGRAM_BOT_TOKEN"));
        assertEquals(4, valores.size());
    }

    @Test
    void elEntornoTienePrioridadSobreElFichero() {
        Configuracion config = new Configuracion(
                Map.of("DB_HOST", "db"),
                Map.of("DB_HOST", "localhost", "DB_NAME", "noghost"));

        assertEquals("db", config.get("DB_HOST"));
        assertEquals("noghost", config.get("DB_NAME"));
    }

    @Test
    void valorVacioCuentaComoNoDefinido() {
        Configuracion config = new Configuracion(
                Map.of("PAYMENT_MODE", ""),
                Map.of("TELEGRAM_BOT_TOKEN", ""));

        assertNull(config.get("TELEGRAM_BOT_TOKEN"));
        assertEquals("off", config.get("PAYMENT_MODE", "off"));
        assertEquals("mail", config.get("SMTP_HOST", "mail"));
    }

    @Test
    void buscaElEnvEnLasCarpetasSuperiores(@TempDir Path raiz) throws IOException {
        Path env = Files.writeString(raiz.resolve(".env"), "DB_NAME=pruebas\n");
        Path subcarpeta = Files.createDirectories(raiz.resolve("app"));

        Path encontrado = Configuracion.buscarFicheroEnv(subcarpeta);

        assertEquals(env, encontrado);
        assertEquals("pruebas", Configuracion.leerFichero(encontrado).get("DB_NAME"));
    }
}
