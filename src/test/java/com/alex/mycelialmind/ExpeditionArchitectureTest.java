package com.alex.mycelialmind;

import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ExpeditionArchitectureTest {
    @Test
    void expeditionLogicMustNotDependOnClientOnlyClasses() {
        var hiveClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackagesOf(PostMatriarchExpeditionRules.class);

        noClasses().that().haveNameMatching("com\\.alex\\.mycelialmind\\.hive\\.PostMatriarchExpedition.*")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.alex.mycelialmind.client..",
                        "com.alex.mycelialmind.mixin.client..",
                        "net.minecraft.client..",
                        "net.neoforged.neoforge.client..",
                        "com.mojang.blaze3d..")
                .because("expedition rules, persistence, and server logic must load on a dedicated server")
                .check(hiveClasses);
    }
}
