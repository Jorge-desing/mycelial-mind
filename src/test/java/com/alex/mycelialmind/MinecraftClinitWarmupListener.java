package com.alex.mycelialmind;

import java.util.Objects;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;

/**
 * Pre-initializes cyclic Minecraft static initializers ({@code ResourceLocation <-> Style <-> Component <-> Registries})
 * on a single thread before JUnit 5 parallel test workers start.
 */
public final class MinecraftClinitWarmupListener implements LauncherSessionListener {
    @Override
    public void launcherSessionOpened(LauncherSession session) {
        Objects.requireNonNull(ResourceLocation.withDefaultNamespace("air"));
        Objects.requireNonNull(Style.EMPTY);
        Objects.requireNonNull(Component.empty());
        Objects.requireNonNull(Registries.ITEM);
    }
}
