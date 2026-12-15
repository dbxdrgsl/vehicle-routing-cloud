package ro.uaic.vros;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;
class ArchitectureTest {
    @Test void rejectsIntentionalBoundaryViolationInSeparateFixture() {
        var modules=ApplicationModules.of("lab8.boundaryfixture", (com.tngtech.archunit.core.importer.ImportOption) location -> true);
        org.assertj.core.api.Assertions.assertThatThrownBy(modules::verify)
            .isInstanceOf(org.springframework.modulith.core.Violations.class)
            .hasMessageContaining("Hidden");
    }
    @Test void modulesHaveNoCyclesOrIllegalDependencies() {
        var modules=ApplicationModules.of(VrosApplication.class);
        modules.verify();
        new Documenter(modules).writeDocumentation();
    }
}