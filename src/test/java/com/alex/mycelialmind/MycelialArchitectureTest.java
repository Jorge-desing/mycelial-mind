package com.alex.mycelialmind;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.GeneralCodingRules;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Headless ArchUnit architectural boundary suite enforcing client/server safety,
 * Mixin isolation, optional compileOnly mod isolation, and domain/layer boundaries.
 */
@Execution(ExecutionMode.CONCURRENT)
class MycelialArchitectureTest {

    private static final String[] CLIENT_ONLY_PACKAGES = {
        "com.alex.mycelialmind.client..",
        "com.alex.mycelialmind.mixin.client..",
        "net.minecraft.client..",
        "net.neoforged.neoforge.client..",
        "com.mojang.blaze3d.."
    };

    private static final String[] VANILLA_CLIENT_PACKAGES = {
        "net.minecraft.client..", "net.neoforged.neoforge.client..", "com.mojang.blaze3d.."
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
            "dev.latvian.mods.kubejs..", "com.alex.mycelialmind.compat.kubejs..");

    /**
     * Audited common-package classes that legitimately guard client calls via
     * FMLEnvironment.dist, Dist.CLIENT, or playToClient packet handlers.
     */
    private static final String DOCUMENTED_CLIENT_BRIDGES_REGEX = "com\\.alex\\.mycelialmind\\.("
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

    private static final Set<String> MIXIN_HOOK_ANNOTATIONS = Set.of(
            "org.spongepowered.asm.mixin.Unique",
            "org.spongepowered.asm.mixin.Overwrite",
            "org.spongepowered.asm.mixin.Shadow",
            "org.spongepowered.asm.mixin.gen.Accessor",
            "org.spongepowered.asm.mixin.gen.Invoker",
            "org.spongepowered.asm.mixin.injection.Inject",
            "org.spongepowered.asm.mixin.injection.Redirect",
            "org.spongepowered.asm.mixin.injection.ModifyArg",
            "org.spongepowered.asm.mixin.injection.ModifyArgs",
            "org.spongepowered.asm.mixin.injection.ModifyVariable",
            "org.spongepowered.asm.mixin.injection.ModifyConstant",
            "com.llamalad7.mixinextras.injector.ModifyReturnValue",
            "com.llamalad7.mixinextras.injector.ModifyExpressionValue",
            "com.llamalad7.mixinextras.injector.WrapWithCondition",
            "com.llamalad7.mixinextras.injector.v2.WrapWithCondition",
            "com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation",
            "com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod");

    private static JavaClasses modClasses;
    private static JavaClasses compatClasses;
    private static JavaClasses nonCompatClasses;
    private static JavaClasses nonMixinClasses;
    private static JavaClasses nonDatagenClasses;
    private static JavaClasses nonGameTestClasses;

    @BeforeAll
    static void importModClasses() {
        Path mainClassesDir = Path.of("build/classes/java/main");
        if (Files.isDirectory(mainClassesDir)) {
            modClasses = new ClassFileImporter().importPath(mainClassesDir);
        } else {
            modClasses = new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages("com.alex.mycelialmind");
        }
        compatClasses = modClasses.that(JavaClass.Predicates.resideInAPackage("com.alex.mycelialmind.compat.."));
        nonCompatClasses =
                modClasses.that(JavaClass.Predicates.resideOutsideOfPackage("com.alex.mycelialmind.compat.."));
        nonMixinClasses = modClasses.that(JavaClass.Predicates.resideOutsideOfPackage("com.alex.mycelialmind.mixin.."));
        nonDatagenClasses =
                modClasses.that(JavaClass.Predicates.resideOutsideOfPackage("com.alex.mycelialmind.datagen.."));
        nonGameTestClasses =
                modClasses.that(JavaClass.Predicates.resideOutsideOfPackage("com.alex.mycelialmind.test.."));
    }

    @Nested
    class ClientServerBoundary {

        @Test
        void expeditionLogicMustNotDependOnClientOnlyClasses() {
            noClasses()
                    .that()
                    .haveNameMatching("com\\.alex\\.mycelialmind\\.hive\\.PostMatriarchExpedition.*")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because("expedition rules, persistence, and server logic must load on a dedicated server")
                    .check(modClasses);
        }

        @Test
        void coreServerPackagesMustNotDependOnClientOnlyClasses() {
            noClasses()
                    .that()
                    .resideInAnyPackage(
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
                            "com.alex.mycelialmind.registry..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because(
                            "core server gameplay, registry, persistence, and AI packages must load safely on Dist.DEDICATED_SERVER")
                    .check(modClasses);
        }

        @Test
        void commonPackagesMayOnlyTouchClientViaDocumentedBridges() {
            noClasses()
                    .that()
                    .resideInAnyPackage(
                            "com.alex.mycelialmind",
                            "com.alex.mycelialmind.item..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.network..",
                            "com.alex.mycelialmind.util..")
                    .and()
                    .haveNameNotMatching(DOCUMENTED_CLIENT_BRIDGES_REGEX)
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because(
                            "common packages must not reference client-only classes except through audited dist-guarded bridges")
                    .check(modClasses);
        }

        @Test
        void headlessPolicyAndClientConfigMustRemainClientClassFree() {
            noClasses()
                    .that()
                    .haveNameMatching(
                            "com\\.alex\\.mycelialmind\\.(config\\.MycelialClientConfig|util\\.MycelialClientMixinPolicy)(\\$.*)?")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(VANILLA_CLIENT_PACKAGES)
                    .because(
                            "MycelialClientConfig and MycelialClientMixinPolicy are tested headlessly without Minecraft client classes")
                    .check(modClasses);
        }
    }

    @Nested
    class MixinIsolation {

        @Test
        void mixinAnnotatedClassesMustResideInMixinPackage() {
            classes()
                    .that()
                    .areAnnotatedWith(Mixin.class)
                    .should()
                    .resideInAPackage("com.alex.mycelialmind.mixin..")
                    .because(
                            "all @Mixin classes must live inside com.alex.mycelialmind.mixin.. as declared in mycelialmind.mixins.json")
                    .check(modClasses);
        }

        @Test
        void commonMixinsMustNotDependOnClientOnlyClasses() {
            noClasses()
                    .that()
                    .resideInAPackage("com.alex.mycelialmind.mixin")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(CLIENT_ONLY_PACKAGES)
                    .because("common mixins run on dedicated servers and must not reference client-only packages")
                    .check(modClasses);
        }

        @Test
        void nonMixinClassesMustOnlyReferenceMixinAccessorInterfaces() {
            DescribedPredicate<JavaClass> concreteMixinClasses = JavaClass.Predicates.resideInAPackage(
                            "com.alex.mycelialmind.mixin..")
                    .and(DescribedPredicate.not(JavaClass.Predicates.INTERFACES));

            noClasses()
                    .should()
                    .dependOnClassesThat(concreteMixinClasses)
                    .because(
                            "production code outside mixin.. may only call @Accessor/@Invoker interfaces, never concrete @Mixin classes")
                    .check(nonMixinClasses);
        }

        @Test
        void mixinHelperMethodsMustBeAnnotatedWithUnique() {
            ArchCondition<JavaClass> haveUniqueOnNonHookMethods =
                    new ArchCondition<>("annotate all non-hook helper methods with @Unique") {
                        @Override
                        public void check(JavaClass javaClass, ConditionEvents events) {
                            for (JavaMethod method : javaClass.getMethods()) {
                                if (method.getModifiers().contains(JavaModifier.SYNTHETIC)
                                        || method.getModifiers().contains(JavaModifier.BRIDGE)) {
                                    continue;
                                }
                                boolean isHookOrUnique = method.isAnnotatedWith(Unique.class)
                                        || method.getAnnotations().stream()
                                                .anyMatch(ann -> MIXIN_HOOK_ANNOTATIONS.contains(
                                                        ann.getRawType().getName()));
                                if (!isHookOrUnique) {
                                    events.add(
                                            SimpleConditionEvent.violated(
                                                    method,
                                                    method.getFullName()
                                                            + " in @Mixin class must be annotated with @Unique or a Mixin/MixinExtras hook annotation"));
                                }
                            }
                        }
                    };

            classes()
                    .that()
                    .areAnnotatedWith(Mixin.class)
                    .and()
                    .areNotInterfaces()
                    .should(haveUniqueOnNonHookMethods)
                    .because(
                            "helper methods inside concrete @Mixin classes must be annotated with @Unique to avoid target class collisions")
                    .check(modClasses);
        }
    }

    @Nested
    class OptionalCompatIsolation {

        @Test
        void optionalModApisMustNotLeakOutsideCompatPackage() {
            noClasses()
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(OPTIONAL_MOD_API_PACKAGES)
                    .because(
                            "optional compileOnly mod APIs must stay isolated inside com.alex.mycelialmind.compat.. so the mod runs standalone")
                    .check(nonCompatClasses);
        }

        @Test
        void eachOptionalModApiMustStayInsideItsOwnCompatSubpackage() {
            ArchCondition<JavaClass> stayInsideOwningCompatSubpackage =
                    new ArchCondition<>("reference optional mod APIs only from their owning compat subpackage") {
                        @Override
                        public void check(JavaClass javaClass, ConditionEvents events) {
                            String sourcePkg = javaClass.getPackageName();
                            for (Dependency dep : javaClass.getDirectDependenciesFromSelf()) {
                                String targetPkg = dep.getTargetClass().getPackageName();
                                for (var entry : OPTIONAL_MOD_SUBPACKAGES.entrySet()) {
                                    String apiPkg = stripTrailingWildcard(entry.getKey());
                                    String ownerPkg = stripTrailingWildcard(entry.getValue());
                                    if (isInPackage(targetPkg, apiPkg) && !isInPackage(sourcePkg, ownerPkg)) {
                                        events.add(SimpleConditionEvent.violated(
                                                javaClass,
                                                dep.getDescription()
                                                        + " ("
                                                        + entry.getKey()
                                                        + " must only be referenced inside "
                                                        + entry.getValue()
                                                        + ")"));
                                    }
                                }
                            }
                        }
                    };

            classes().should(stayInsideOwningCompatSubpackage).check(compatClasses);
        }

        private static String stripTrailingWildcard(String pattern) {
            return pattern.endsWith("..") ? pattern.substring(0, pattern.length() - 2) : pattern;
        }

        private static boolean isInPackage(String pkg, String basePkg) {
            return pkg.equals(basePkg) || pkg.startsWith(basePkg + ".");
        }
    }

    @Nested
    class LayerAndDomainBoundaries {

        @Test
        void productionCodeMustNotDependOnDatagen() {
            noClasses()
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.alex.mycelialmind.datagen..")
                    .because("runtime production code must not depend on NeoForge data generation providers")
                    .check(nonDatagenClasses);
        }

        @Test
        void productionCodeMustNotDependOnGameTests() {
            noClasses()
                    .that()
                    .haveNameNotMatching("com\\.alex\\.mycelialmind\\.MycelialMind(\\$.*)?")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.alex.mycelialmind.test..")
                    .because(
                            "production systems must not depend on @GameTest suites (only MycelialMind registers MycelialGameTestRegistry)")
                    .check(nonGameTestClasses);
        }

        @Test
        void configPackageMustNotDependOnGameplayOrClientLayers() {
            noClasses()
                    .that()
                    .resideInAPackage("com.alex.mycelialmind.config..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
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
                            "com.alex.mycelialmind.mixin..")
                    .because(
                            "config specs must remain low-level without pulling in gameplay, network, or client layers")
                    .check(modClasses);
        }

        @Test
        void hiveBrainEngineMustRemainDecoupledFromClientCommandCompatAndMixins() {
            noClasses()
                    .that()
                    .resideInAPackage("com.alex.mycelialmind.entity.ai.brain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.alex.mycelialmind.client..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.compat..",
                            "com.alex.mycelialmind.datagen..",
                            "com.alex.mycelialmind.test..",
                            "com.alex.mycelialmind.mixin..")
                    .because(
                            "the clean-room HiveBrain engine must stay decoupled from client rendering, commands, optional compat, datagen, tests, and mixins")
                    .check(modClasses);
        }

        @Test
        void recipeAndDataPackagesMustNotDependOnClientCommandDatagenTestOrMixins() {
            noClasses()
                    .that()
                    .resideInAnyPackage("com.alex.mycelialmind.recipe..", "com.alex.mycelialmind.data..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.alex.mycelialmind.client..",
                            "com.alex.mycelialmind.command..",
                            "com.alex.mycelialmind.datagen..",
                            "com.alex.mycelialmind.test..",
                            "com.alex.mycelialmind.mixin..")
                    .because(
                            "recipes and datapack reload listeners must stay independent of client, commands, datagen, tests, and mixins")
                    .check(modClasses);
        }
    }

    @Nested
    class RuntimeHygiene {

        @Test
        void productionCodeMustNotAccessStandardStreams() {
            noClasses()
                    .should(GeneralCodingRules.ACCESS_STANDARD_STREAMS)
                    .because(
                            "mod runtime code must use SLF4J LOGGER instead of System.out / System.err / printStackTrace")
                    .check(modClasses);
        }

        @Test
        void productionCodeMustNotUseJavaUtilLogging() {
            noClasses()
                    .should(GeneralCodingRules.USE_JAVA_UTIL_LOGGING)
                    .because("mod runtime code must use SLF4J LOGGER instead of java.util.logging")
                    .check(modClasses);
        }

        @Test
        void productionCodeMustNotCallThreadSleep() {
            noClasses()
                    .should()
                    .callMethod(Thread.class, "sleep", long.class)
                    .orShould()
                    .callMethod(Thread.class, "sleep", long.class, int.class)
                    .because("blocking server or render threads with Thread.sleep causes freezes and TPS spikes")
                    .check(modClasses);
        }
    }

    @Nested
    class NeoForgeConventions {

        @Test
        void deferredRegistersMustResideInRegistryPackage() {
            noFields()
                    .that()
                    .areDeclaredInClassesThat()
                    .resideOutsideOfPackage("com.alex.mycelialmind.registry..")
                    .should()
                    .haveRawType(JavaClass.Predicates.assignableTo(DeferredRegister.class))
                    .because(
                            "all DeferredRegister declarations must be centralized in com.alex.mycelialmind.registry..")
                    .check(modClasses);
        }

        @Test
        void customPacketPayloadsMustResideInNetworkPackage() {
            classes()
                    .that()
                    .implement(CustomPacketPayload.class)
                    .should()
                    .resideInAPackage("com.alex.mycelialmind.network..")
                    .because(
                            "all NeoForge CustomPacketPayload contracts must reside in com.alex.mycelialmind.network..")
                    .check(modClasses);
        }

        @Test
        void containerMenusMustResideInMenuPackage() {
            classes()
                    .that()
                    .areAssignableTo(AbstractContainerMenu.class)
                    .should()
                    .resideInAPackage("com.alex.mycelialmind.menu..")
                    .because("all AbstractContainerMenu implementations must reside in com.alex.mycelialmind.menu..")
                    .check(modClasses);
        }

        @Test
        void clientScreensMustResideInClientScreenPackage() {
            classes()
                    .that()
                    .areAssignableTo("net.minecraft.client.gui.screens.Screen")
                    .should()
                    .resideInAPackage("com.alex.mycelialmind.client.screen..")
                    .because("all client Screen implementations must reside in com.alex.mycelialmind.client.screen..")
                    .check(modClasses);
        }

        @Test
        void blockEntitiesMustResideInBlockEntityPackage() {
            classes()
                    .that()
                    .areAssignableTo(BlockEntity.class)
                    .should()
                    .resideInAPackage("com.alex.mycelialmind.block.entity..")
                    .because("all BlockEntity implementations must reside in com.alex.mycelialmind.block.entity..")
                    .check(modClasses);
        }

        @Test
        void packetDistributorSendToPlayerMustRouteThroughModNetworking() {
            noClasses()
                    .that()
                    .doNotHaveFullyQualifiedName("com.alex.mycelialmind.network.ModNetworking")
                    .should()
                    .callMethodWhere(com.tngtech.archunit.core.domain.JavaCall.Predicates.target(
                                    com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner(
                                            JavaClass.Predicates.equivalentTo(
                                                    net.neoforged.neoforge.network.PacketDistributor.class)))
                            .and(com.tngtech.archunit.core.domain.JavaCall.Predicates.target(
                                    com.tngtech.archunit.core.domain.properties.HasName.Predicates.name(
                                            "sendToPlayer"))))
                    .because(
                            "all server-to-player sends must route through ModNetworking.sendToPlayerIfReady/sendToAllReady/sendToPlayersInLevelReady to guard FakePlayer null connections")
                    .check(modClasses);
        }
    }

    @Nested
    class PackageCycles {

        @Test
        void hiveBrainSubpackagesMustBeFreeOfCycles() {
            SlicesRuleDefinition.slices()
                    .matching("com.alex.mycelialmind.entity.ai.brain.(behaviour|btree|hive|sensor|steering)..")
                    .should()
                    .beFreeOfCycles()
                    .because(
                            "HiveBrain feature subpackages (excluding shared core kernel) must form an acyclic dependency graph")
                    .check(modClasses);
        }

        @Test
        void compatSubpackagesMustBeFreeOfCycles() {
            SlicesRuleDefinition.slices()
                    .matching("com.alex.mycelialmind.compat.(*)..")
                    .should()
                    .beFreeOfCycles()
                    .because("optional mod integration subpackages must remain acyclic and independent")
                    .check(modClasses);
        }
    }
}
