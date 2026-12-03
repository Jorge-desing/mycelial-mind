package com.alex.mycelialmind;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Map;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Headless ArchUnit architectural boundary suite enforcing client/server safety,
 * Mixin isolation, optional compileOnly mod isolation, and domain/layer boundaries.
 */
class MycelialArchitectureTest {

    private static final String[] CLIENT_ONLY_PACKAGES = {
            "com.alex.mycelialmind.client..",
            "com.alex.mycelialmind.mixin.client..",
            "net.minecraft.client..",
            "net.neoforged.neoforge.client..",
            "com.mojang.blaze3d.."
    };

    private static final String[] VANILLA_CLIENT_PACKAGES = {
            "net.minecraft.client..",
            "net.neoforged.neoforge.client..",
            "com.mojang.blaze3d.."
    };

    private static final String[] OPTIONAL_MOD_API_PACKAGES = {
            "top.theillusivec4.curios..",
            "snownee.jade..",
            "dev.emi.emi..",
            "mezz.jei..",
            "net.irisshaders..",
            "com.klikli_dev.modonomicon..",
            "mod.azure.azurelib..",
            "journeymap..",
            "mcjty.theoneprobe..",
            "dev.latvian.mods.kubejs.."
    };

    private static final Map<String, String> OPTIONAL_MOD_SUBPACKAGES = Map.of(
            "top.theillusivec4.curios..", "com.alex.mycelialmind.compat.curios..",
            "snownee.jade..", "com.alex.mycelialmind.compat.jade..",
            "dev.emi.emi..", "com.alex.mycelialmind.compat.emi..",
            "mezz.jei..", "com.alex.mycelialmind.compat.jei..",
            "net.irisshaders..", "com.alex.mycelialmind.compat.iris..",
            "com.klikli_dev.modonomicon..", "com.alex.mycelialmind.compat.modonomicon..",
            "mod.azure.azurelib..", "com.alex.mycelialmind.compat.azurelib..",
            "journeymap..", "com.alex.mycelialmind.compat.journeymap..",
            "mcjty.theoneprobe..", "com.alex.mycelialmind.compat.top..",
            "dev.latvian.mods.kubejs..", "com.alex.mycelialmind.compat.kubejs.."
    );

    /**
     * Audited common-package classes that legitimately guard client calls via
     * FMLEnvironment.dist, Dist.CLIENT, or playToClient packet handlers.
     */
    private static final String DOCUMENTED_CLIENT_BRIDGES_REGEX =
            "com\\.alex\\.mycelialmind\\.("
                    + "MycelialMind"
                    + "|command\\.MycelialCommands"
                    + "|item\\.BioScannerItem"
                    + "|item\\.MycelialCodexItem"
                    + "|network\\.ClientCycleCache"
                    + "|network\\.ClientDiscoveryCache"
                    + "|network\\.CycleProtocolSyncPayload"
                    + "|network\\.SovereignColonySyncPayload"
                    + "|util\\.ClientTooltipHelper\\$ClientShiftQuery"
                    + ")(\\$.*)?";

    private static JavaClasses modClasses;

    @BeforeAll
    static void importModClasses() {
        modClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.alex.mycelialmind");
    }

    @Nested
    class ClientServerBoundary {

        @Test
        void expeditionLogicMustNotDependOnClientOnlyClasses() {
            noClasses().that().haveNameMatching("com\\.alex\\.mycelialmind\\.hive\\.PostMatriarchExpedition.*")
                    .should().dependOnClassesThat().resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because("expedition rules, persistence, and server logic must load on a dedicated server")
                    .check(modClasses);
        }

        @Test
        void coreServerPackagesMustNotDependOnClientOnlyClasses() {
            noClasses().that().resideInAnyPackage(
                            "com.alex.mycelialmind.hive..",
                            "com.alex.mycelialmind.colony..",
                            "com.alex.mycelialmind.diplomacy..",
                            "com.alex.mycelialmind.symbiosis..",
                            "com.alex.mycelialmind.world..",
                            "com.alex.mycelialmind.entity..",
                            "com.alex.mycelialmind.block..",
                            "com.alex.mycelialmind.menu..",
                            "com.alex.mycelialmind.config..",
                            "com.alex.mycelialmind.data..",
                            "com.alex.mycelialmind.recipe..",
                            "com.alex.mycelialmind.registry.."
                    )
                    .should().dependOnClassesThat().resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because("core server gameplay, registry, persistence, and AI packages must load safely on Dist.DEDICATED_SERVER")
                    .check(modClasses);
        }

        @Test
        void commonPackagesMayOnlyTouchClientViaDocumentedBridges() {
            noClasses().that().resideInAnyPackage(
                            "com.alex.mycelialmind",
                            "com.alex.mycelialmind.item..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.network..",
                            "com.alex.mycelialmind.util.."
                    )
                    .and().haveNameNotMatching(DOCUMENTED_CLIENT_BRIDGES_REGEX)
                    .should().dependOnClassesThat().resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because("common packages must not reference client-only classes except through audited dist-guarded bridges")
                    .check(modClasses);
        }

        @Test
        void headlessPolicyAndClientConfigMustRemainClientClassFree() {
            noClasses().that().haveNameMatching(
                            "com\\.alex\\.mycelialmind\\.(config\\.MycelialClientConfig|util\\.MycelialClientMixinPolicy)(\\$.*)?"
                    )
                    .should().dependOnClassesThat().resideInAnyPackage(VANILLA_CLIENT_PACKAGES)
                    .because("MycelialClientConfig and MycelialClientMixinPolicy are tested headlessly without Minecraft client classes")
                    .check(modClasses);
        }
    }

    @Nested
    class MixinIsolation {

        @Test
        void mixinAnnotatedClassesMustResideInMixinPackage() {
            classes().that().areAnnotatedWith(Mixin.class)
                    .should().resideInAPackage("com.alex.mycelialmind.mixin..")
                    .because("all @Mixin classes must live inside com.alex.mycelialmind.mixin.. as declared in mycelialmind.mixins.json")
                    .check(modClasses);
        }

        @Test
        void commonMixinsMustNotDependOnClientOnlyClasses() {
            noClasses().that().resideInAPackage("com.alex.mycelialmind.mixin")
                    .should().dependOnClassesThat().resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because("common mixins run on dedicated servers and must not reference client-only packages")
                    .check(modClasses);
        }

        @Test
        void nonMixinClassesMustOnlyReferenceMixinAccessorInterfaces() {
            DescribedPredicate<JavaClass> concreteMixinClasses =
                    JavaClass.Predicates.resideInAPackage("com.alex.mycelialmind.mixin..")
                            .and(DescribedPredicate.not(JavaClass.Predicates.INTERFACES));

            noClasses().that().resideOutsideOfPackage("com.alex.mycelialmind.mixin..")
                    .should().dependOnClassesThat(concreteMixinClasses)
                    .because("production code outside mixin.. may only call @Accessor/@Invoker interfaces, never concrete @Mixin classes")
                    .check(modClasses);
        }
    }

    @Nested
    class OptionalCompatIsolation {

        @Test
        void optionalModApisMustNotLeakOutsideCompatPackage() {
            noClasses().that().resideOutsideOfPackage("com.alex.mycelialmind.compat..")
                    .should().dependOnClassesThat().resideInAnyPackage(OPTIONAL_MOD_API_PACKAGES)
                    .because("optional compileOnly mod APIs must stay isolated inside com.alex.mycelialmind.compat.. so the mod runs standalone")
                    .check(modClasses);
        }

        @Test
        void eachOptionalModApiMustStayInsideItsOwnCompatSubpackage() {
            for (var entry : OPTIONAL_MOD_SUBPACKAGES.entrySet()) {
                String apiPackage = entry.getKey();
                String owningCompatSubpackage = entry.getValue();
                noClasses().that().resideOutsideOfPackage(owningCompatSubpackage)
                        .should().dependOnClassesThat().resideInAPackage(apiPackage)
                        .because(apiPackage + " must only be referenced inside " + owningCompatSubpackage)
                        .check(modClasses);
            }
        }
    }

    @Nested
    class LayerAndDomainBoundaries {

        @Test
        void productionCodeMustNotDependOnDatagen() {
            noClasses().that().resideOutsideOfPackage("com.alex.mycelialmind.datagen..")
                    .should().dependOnClassesThat().resideInAPackage("com.alex.mycelialmind.datagen..")
                    .because("runtime production code must not depend on NeoForge data generation providers")
                    .check(modClasses);
        }

        @Test
        void productionCodeMustNotDependOnGameTests() {
            noClasses().that().resideOutsideOfPackage("com.alex.mycelialmind.test..")
                    .and().haveNameNotMatching("com\\.alex\\.mycelialmind\\.MycelialMind(\\$.*)?")
                    .should().dependOnClassesThat().resideInAPackage("com.alex.mycelialmind.test..")
                    .because("production systems must not depend on @GameTest suites (only MycelialMind registers MycelialGameTestRegistry)")
                    .check(modClasses);
        }

        @Test
        void configPackageMustNotDependOnGameplayOrClientLayers() {
            noClasses().that().resideInAPackage("com.alex.mycelialmind.config..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.alex.mycelialmind.client..",
                            "com.alex.mycelialmind.entity..",
                            "com.alex.mycelialmind.item..",
                            "com.alex.mycelialmind.menu..",
                            "com.alex.mycelialmind.network..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.world..",
                            "com.alex.mycelialmind.hive..",
                            "com.alex.mycelialmind.colony..",
                            "com.alex.mycelialmind.diplomacy..",
                            "com.alex.mycelialmind.symbiosis..",
                            "com.alex.mycelialmind.datagen..",
                            "com.alex.mycelialmind.test..",
                            "com.alex.mycelialmind.compat..",
                            "com.alex.mycelialmind.mixin.."
                    )
                    .because("config specs must remain low-level without pulling in gameplay, network, or client layers")
                    .check(modClasses);
        }

        @Test
        void hiveBrainEngineMustRemainDecoupledFromClientCommandCompatAndMixins() {
            noClasses().that().resideInAPackage("com.alex.mycelialmind.entity.ai.brain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.alex.mycelialmind.client..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.compat..",
                            "com.alex.mycelialmind.datagen..",
                            "com.alex.mycelialmind.test..",
                            "com.alex.mycelialmind.mixin.."
                    )
                    .because("the clean-room HiveBrain engine must stay decoupled from client rendering, commands, optional compat, datagen, tests, and mixins")
                    .check(modClasses);
        }

        @Test
        void recipeAndDataPackagesMustNotDependOnClientCommandDatagenTestOrMixins() {
            noClasses().that().resideInAnyPackage(
                            "com.alex.mycelialmind.recipe..",
                            "com.alex.mycelialmind.data.."
                    )
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.alex.mycelialmind.client..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.datagen..",
                            "com.alex.mycelialmind.test..",
                            "com.alex.mycelialmind.mixin.."
                    )
                    .because("recipes and datapack reload listeners must stay independent of client, commands, datagen, tests, and mixins")
                    .check(modClasses);
        }
    }
}
