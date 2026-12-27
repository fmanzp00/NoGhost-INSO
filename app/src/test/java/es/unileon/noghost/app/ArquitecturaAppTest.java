package es.unileon.noghost.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Comprueba la separación MVC estricta en {@code app} (RNF-10): las pantallas y controladores
 * FXML no usan {@code java.sql} ni acceden directamente a los DAO.
 */
class ArquitecturaAppTest {

    private static JavaClasses clasesApp;

    @BeforeAll
    static void importarClases() {
        clasesApp = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("es.unileon.noghost.app");
    }

    @Test
    void laInterfazNoUsaJavaSqlNiDependeDelBot() {
        noClasses()
                .that().resideInAPackage("es.unileon.noghost.app..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("java.sql..", "es.unileon.noghost.bot..")
                .because("la capa de vista JavaFX no puede ejecutar SQL ni acoplarse al bot")
                .check(clasesApp);
    }

    @Test
    void losControladoresDeVistaNoUsanDaoDirectamente() {
        // TODO(PT0.F #3): retirar la excepción de ServiciosControlador cuando se fusione la PR #3.
        noClasses()
                .that().resideInAPackage("es.unileon.noghost.app..")
                .and().haveNameNotMatching(".*\\.ServiciosControlador(\\$.*)?")
                .should().dependOnClassesThat()
                .resideInAPackage("..persistencia..")
                .orShould().dependOnClassesThat()
                .haveNameMatching(".*(DAO|DAOBase)(\\$.*)?")
                .because("en MVC estricto las vistas y controladores FXML llaman a controladores de core, nunca a un DAO")
                .check(clasesApp);
    }
}
