package pe.facturacion.arquitectura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import jakarta.persistence.Entity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.repository.Repository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.auth.web.JwtAuthFilter;
import pe.facturacion.common.seguridad.ContextoUsuario;

import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Reglas de arquitectura del plan, comprobadas en cada {@code mvn test}.
 * Si una falla, el mensaje indica la clase y la dependencia que la incumple.
 */
@AnalyzeClasses(packages = "pe.facturacion", importOptions = ImportOption.DoNotIncludeTests.class)
class ReglasArquitecturaTest {

    /** Módulos funcionales; common es el núcleo compartido y todos pueden usarlo. */
    private static final List<String> MODULOS = List.of("auth", "empresa", "usuario", "catalogo", "terceros", "compras", "inventario", "ventas",
            "tesoreria", "reportes");

    @ArchTest
    static final ArchRule sinCiclosEntreModulos =
            slices().matching("pe.facturacion.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule commonNoDependeDeLosModulos = noClasses()
            .that().resideInAPackage("pe.facturacion.common..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    MODULOS.stream().map(m -> "pe.facturacion." + m + "..").toArray(String[]::new));

    @ArchTest
    static final ArchRule webNoUsaInfraestructura = noClasses()
            .that().resideInAPackage("..web..")
            .should().dependOnClassesThat().resideInAPackage("..infra..")
            .because("los controladores pasan por la capa de aplicación, nunca por los repositorios");

    @ArchTest
    static final ArchRule aplicacionNoUsaWeb = noClasses()
            .that().resideInAPackage("..aplicacion..")
            .should().dependOnClassesThat().resideInAPackage("..web..");

    @ArchTest
    static final ArchRule dominioIndependiente = noClasses()
            .that().resideInAPackage("..dominio..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..web..", "..aplicacion..", "..infra..",
                    "org.springframework.web..", "jakarta.servlet..")
            .because("el dominio no conoce HTTP ni los casos de uso");

    /** Un módulo usa a otro por su aplicación o su dominio, nunca por su web ni sus repositorios. */
    @ArchTest
    static final ArchRule modulosSoloPorSuApiPublica = CompositeArchRule.of(MODULOS.stream()
            .map(m -> noClasses()
                    .that().resideOutsideOfPackage("pe.facturacion." + m + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "pe.facturacion." + m + ".web..", "pe.facturacion." + m + ".infra.."))
            .map(ArchRule.class::cast)
            .toList());

    @ArchTest
    static final ArchRule sinContextoEstatico = noClasses()
            .that().doNotHaveFullyQualifiedName(ContextoUsuario.class.getName())
            .and().doNotHaveFullyQualifiedName(JwtAuthFilter.class.getName())
            .should().dependOnClassesThat().areAssignableTo(SecurityContextHolder.class)
            .because("el usuario actual se obtiene inyectando ContextoUsuario");

    @ArchTest
    static final ArchRule entidadesSinSettersPublicos = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(Entity.class)
            .and().arePublic()
            .should().haveNameNotMatching("set[A-Z].*")
            .because("las entidades protegen sus invariantes con métodos de negocio");

    @ArchTest
    static final ArchRule controladoresEnWeb = classes()
            .that().areAnnotatedWith(RestController.class)
            .should().resideInAPackage("..web..");

    @ArchTest
    static final ArchRule repositoriosEnInfra = classes()
            .that().areAssignableTo(Repository.class)
            .should().resideInAPackage("..infra..");

    @ArchTest
    static final ArchRule sinInyeccionPorCampo = noFields()
            .should().beAnnotatedWith(Autowired.class)
            .because("las dependencias se reciben por constructor");
}
