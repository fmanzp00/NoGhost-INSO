package es.unileon.noghost;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.sql.Connection;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Comprueba de forma automática las reglas de arquitectura de {@code core} (MVC y DAO, RNF-10):
 * el dominio y el control no dependen de JavaFX ni de los módulos de interfaz, y solo la capa
 * de persistencia usa {@code java.sql}.
 */
class ArquitecturaCoreTest {

    private static JavaClasses clasesCore;

    @BeforeAll
    static void importarClases() {
        clasesCore = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("es.unileon.noghost");
    }

    static ArchRule reglaCoreSinInterfazGraficaNiBot() {
        return noClasses()
                .that().resideOutsideOfPackages("..app..", "..bot..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("javafx..", "es.unileon.noghost.app..", "es.unileon.noghost.bot..")
                .because("core es compartido por la app y el bot y no puede acoplarse a JavaFX ni a la interfaz");
    }

    static ArchRule reglaSoloPersistenciaUsaJavaSql() {
        return noClasses()
                .that().resideOutsideOfPackage("..persistencia..")
                .and().haveNameNotMatching(".*(DAO|DAOBase|GestorConexiones)(\\$.*)?")
                .should().dependOnClassesThat()
                .resideInAPackage("java.sql..")
                .because("solo los DAO, DAOBase y GestorConexiones pueden usar java.sql");
    }

    @Test
    void coreNoDependeDeJavaFxNiDeModulosDeInterfaz() {
        reglaCoreSinInterfazGraficaNiBot().check(clasesCore);
    }

    @Test
    void soloLosDaoYGestorConexionesUsanJavaSql() {
        reglaSoloPersistenciaUsaJavaSql().check(clasesCore);
    }

    @Test
    void elTestDeArquitecturaFallaSiUnaClaseRompeUnaRegla() {
        JavaClasses infractora = new ClassFileImporter().importClasses(ClaseDominioConSqlProhibido.class);
        assertThrows(AssertionError.class, () -> reglaSoloPersistenciaUsaJavaSql().check(infractora));
    }

    /** Clase interna de prueba fuera de los DAO que referencia java.sql a propósito. */
    private static final class ClaseDominioConSqlProhibido {
        @SuppressWarnings("unused")
        private Connection conexionProhibida;
    }
}
