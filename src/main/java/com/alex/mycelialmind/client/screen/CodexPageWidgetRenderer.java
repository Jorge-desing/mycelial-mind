package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.data.CodexBookData;
import com.alex.mycelialmind.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Renders structured Codex page widgets (item spotlight, single/dual crafting recipes, 3D entity specimen chamber,
 * callout boxes, and scrollable markdown body text).
 */
public final class CodexPageWidgetRenderer {

    private final Map<String, LivingEntity> entityPreviewCache = new HashMap<>();
    private boolean loggedPreviewError = false;

    @Nullable
    private ItemStack hoveredStack = null;

    public void clearHoveredStack() {
        this.hoveredStack = null;
    }

    @Nullable
    public ItemStack getHoveredStack() {
        return this.hoveredStack;
    }

    /**
     * Renders an item spotlight banner and returns the updated vertical Y cursor.
     */
    public int renderSpotlightWidget(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            CodexBookData.Page page,
            int contentX,
            int y,
            int contentW,
            int mouseX,
            int mouseY) {
        ItemStack stack = resolveItem(page.itemId());
        int frameX = contentX + 4;
        graphics.blit(atlas, frameX, y, 20, 204, 22, 22, 256, 256);
        graphics.renderItem(stack, frameX + 3, y + 3);

        drawScaledText(
                graphics,
                font,
                stack.getHoverName(),
                frameX + 28,
                y + 3,
                contentW - 34,
                MycelialUiPalette.ACCENT_AMBER,
                true);
        drawScaledText(
                graphics,
                font,
                Component.literal(page.itemId()),
                frameX + 28,
                y + 13,
                contentW - 34,
                MycelialUiPalette.TEXT_MUTED,
                false);

        if (mouseX >= frameX && mouseX < frameX + 22 && mouseY >= y && mouseY < y + 22) {
            this.hoveredStack = stack;
        }
        return y + 26;
    }

    /**
     * Renders single or paired crafting/synthesis recipe previews and returns the updated vertical Y cursor.
     */
    public int renderRecipeWidget(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            CodexBookData.Page page,
            int contentX,
            int y,
            int contentW,
            int mouseX,
            int mouseY) {
        boolean hasSecond = page.recipeId2() != null && !page.recipeId2().isBlank();
        int boxH = 56;
        graphics.fill(
                contentX,
                y,
                contentX + contentW,
                y + boxH,
                MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_ELEVATED, 0x99));
        graphics.renderOutline(contentX, y, contentW, boxH, MycelialUiPalette.BORDER_SUBTLE);

        if (hasSecond) {
            int halfW = (contentW - 6) / 2;
            renderSingleRecipeCard(
                    graphics, font, atlas, page.recipeId(), contentX + 2, y + 2, halfW, mouseX, mouseY, true);
            graphics.fill(
                    contentX + halfW + 3,
                    y + 4,
                    contentX + halfW + 4,
                    y + boxH - 4,
                    MycelialUiPalette.DIVIDER_HAIRLINE);
            renderSingleRecipeCard(
                    graphics, font, atlas, page.recipeId2(), contentX + halfW + 5, y + 2, halfW, mouseX, mouseY, true);
        } else {
            renderSingleRecipeCard(
                    graphics, font, atlas, page.recipeId(), contentX + 4, y + 2, contentW - 8, mouseX, mouseY, false);
        }

        Component badge = Component.translatable("gui.mycelialmind.codex.recipe_badge", page.recipeId());
        drawScaledText(
                graphics, font, badge, contentX + 4, y + boxH - 9, contentW - 8, MycelialUiPalette.TEXT_MUTED, false);
        return y + boxH + 4;
    }

    private void renderSingleRecipeCard(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            String recipeIdStr,
            int rx,
            int ry,
            int rw,
            int mouseX,
            int mouseY,
            boolean compact) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        ResourceLocation rl = ResourceLocation.tryParse(recipeIdStr);
        Optional<RecipeHolder<?>> holderOpt =
                level != null && rl != null ? level.getRecipeManager().byKey(rl) : Optional.empty();

        if (holderOpt.isEmpty() || level == null) {
            ItemStack fallback = resolveItem(recipeIdStr);
            int fx = rx + rw / 2 - 11;
            int fy = ry + 10;
            graphics.blit(atlas, fx, fy, 20, 204, 22, 22, 256, 256);
            graphics.renderItem(fallback, fx + 3, fy + 3);
            if (mouseX >= fx && mouseX < fx + 22 && mouseY >= fy && mouseY < fy + 22) {
                this.hoveredStack = fallback;
            }
            return;
        }

        Recipe<?> recipe = holderOpt.get().value();
        ItemStack result = recipe.getResultItem(level.registryAccess());
        NonNullList<Ingredient> ingredients = recipe.getIngredients();

        float scale = compact ? 0.78F : 0.85F;
        int cell = Math.round(16 * scale);

        if (recipe instanceof CraftingRecipe) {
            int gridW = 3;
            int gridH = 3;
            if (recipe instanceof ShapedRecipe shaped) {
                gridW = shaped.getWidth();
                gridH = shaped.getHeight();
            }
            int gx0 = rx + (compact ? 2 : 14);
            int gy0 = ry + 1;
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    int sx = gx0 + c * cell;
                    int sy = gy0 + r * cell;
                    ItemStack ingStack = ItemStack.EMPTY;
                    if (recipe instanceof ShapedRecipe) {
                        if (c < gridW && r < gridH) {
                            int idx = r * gridW + c;
                            if (idx < ingredients.size()) {
                                ingStack = pickCycledIngredient(ingredients.get(idx));
                            }
                        }
                    } else {
                        int idx = r * 3 + c;
                        if (idx < ingredients.size()) {
                            ingStack = pickCycledIngredient(ingredients.get(idx));
                        }
                    }
                    renderScaledSlot(graphics, font, atlas, ingStack, sx, sy, scale, false, mouseX, mouseY);
                }
            }
            int arrowX = gx0 + 3 * cell + (compact ? 3 : 8);
            int arrowY = gy0 + cell;
            graphics.blit(
                    atlas, arrowX, arrowY, Math.round(18 * scale), Math.round(14 * scale), 44, 204, 22, 16, 256, 256);

            int outX = arrowX + Math.round(20 * scale);
            int outY = gy0 + cell - 2;
            renderScaledSlot(graphics, font, atlas, result, outX, outY, scale, true, mouseX, mouseY);
        } else {
            int inX = rx + (compact ? 8 : 26);
            int inY = ry + 11;
            ItemStack inStack = ingredients.isEmpty() ? ItemStack.EMPTY : pickCycledIngredient(ingredients.get(0));
            renderScaledSlot(graphics, font, atlas, inStack, inX, inY, 0.95F, false, mouseX, mouseY);

            int arrowX = inX + 22;
            graphics.blit(atlas, arrowX, inY + 1, 20, 15, 44, 204, 22, 16, 256, 256);

            int outX = arrowX + 24;
            renderScaledSlot(graphics, font, atlas, result, outX, inY - 2, 0.95F, true, mouseX, mouseY);
        }
    }

    private void renderScaledSlot(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            ItemStack stack,
            int x,
            int y,
            float scale,
            boolean isOutput,
            int mouseX,
            int mouseY) {
        int boxSize = Math.round((isOutput ? 20 : 16) * scale);
        if (isOutput) {
            graphics.blit(atlas, x, y, boxSize, boxSize, 20, 204, 22, 22, 256, 256);
        } else {
            graphics.blit(atlas, x, y, boxSize, boxSize, 0, 204, 18, 18, 256, 256);
        }

        if (!stack.isEmpty()) {
            graphics.pose().pushPose();
            float itemOffset = isOutput ? 2.0F * scale : 0.5F * scale;
            graphics.pose().translate(x + itemOffset, y + itemOffset, 0);
            graphics.pose().scale(scale * 0.92F, scale * 0.92F, 1.0F);
            graphics.renderItem(stack, 0, 0);
            graphics.renderItemDecorations(font, stack, 0, 0);
            graphics.pose().popPose();

            if (mouseX >= x && mouseX < x + boxSize && mouseY >= y && mouseY < y + boxSize) {
                this.hoveredStack = stack;
            }
        }
    }

    private static ItemStack pickCycledIngredient(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) {
            return ItemStack.EMPTY;
        }
        int cycle = (int) ((System.currentTimeMillis() / 1200L) % items.length);
        return items[cycle];
    }

    /**
     * Renders a live 3D entity specimen preview containment chamber and metadata block.
     */
    public int renderEntityWidget(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            CodexBookData.Page page,
            int contentX,
            int y,
            int contentW,
            int mouseX,
            int mouseY,
            float pulse) {
        int boxW = 54;
        int boxH = 50;
        boolean reducedMotion = MycelialClientConfig.isReducedUiMotion();
        int borderColor = reducedMotion
                ? MycelialUiPalette.ACCENT_CYAN
                : CodexMarkdownFormatter.lerpBioColor(
                        MycelialUiPalette.ACCENT_CYAN, MycelialUiPalette.ACCENT_LIME, pulse);
        graphics.blit(atlas, contentX, y, boxW, boxH, 108, 228, 54, 28, 256, 256);
        graphics.renderOutline(contentX, y, boxW, boxH, borderColor);
        if (!reducedMotion) {
            int scanY = y + 3 + (int) (((System.currentTimeMillis() / 35L) % Math.max(1, boxH - 8)));
            graphics.fill(
                    contentX + 2,
                    scanY,
                    contentX + boxW - 2,
                    scanY + 1,
                    MycelialUiPalette.withAlpha(MycelialUiPalette.ACCENT_CYAN, 0x55));
        }

        LivingEntity living = getOrCreatePreviewEntity(page.entityId());
        if (living != null) {
            try {
                float bbMax = Math.max(0.8F, Math.max(living.getBbWidth(), living.getBbHeight()));
                float pageScaleFactor = Mth.clamp(page.entityScale(), 0.55F, 1.35F);
                int entityScale = Mth.clamp(Math.round((24.0F * pageScaleFactor) / bbMax), 9, 24);
                boolean hoverBox = mouseX >= contentX && mouseX < contentX + boxW && mouseY >= y && mouseY < y + boxH;
                float angleX = hoverBox
                        ? (float) Math.atan((contentX + boxW / 2.0F - mouseX) / 40.0F)
                        : (reducedMotion ? 0.0F : (float) Math.sin(System.currentTimeMillis() * 0.0012) * 0.55F);
                float angleY = hoverBox ? (float) Math.atan((y + boxH / 2.0F - mouseY) / 40.0F) : -0.08F;
                InventoryScreen.renderEntityInInventoryFollowsAngle(
                        graphics,
                        contentX + 2,
                        y + 2,
                        contentX + boxW - 2,
                        y + boxH - 2,
                        entityScale,
                        0.0625F,
                        angleX,
                        angleY,
                        living);
            } catch (Exception ex) {
                if (!this.loggedPreviewError) {
                    this.loggedPreviewError = true;
                    MycelialMind.LOGGER.debug("Failed to render Codex 3D entity preview for {}", page.entityId(), ex);
                }
                ItemStack egg = resolveSpawnEggOrFallback(page.entityId());
                graphics.renderItem(egg, contentX + boxW / 2 - 8, y + boxH / 2 - 8);
            }
        } else {
            ItemStack egg = resolveSpawnEggOrFallback(page.entityId());
            graphics.renderItem(egg, contentX + boxW / 2 - 8, y + boxH / 2 - 8);
        }

        int infoX = contentX + boxW + 6;
        int infoW = contentW - boxW - 6;
        graphics.fill(
                infoX,
                y,
                infoX + infoW,
                y + boxH,
                MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_ELEVATED, 0x99));
        graphics.renderOutline(infoX, y, infoW, boxH, MycelialUiPalette.BORDER_SUBTLE);

        Component badge = Component.translatable("gui.mycelialmind.codex.entity_badge", page.entityId());
        drawScaledText(graphics, font, badge, infoX + 4, y + 5, infoW - 8, MycelialUiPalette.ACCENT_CYAN, true);

        Component entityDisplayName =
                page.entityNameKey() != null && !page.entityNameKey().isBlank()
                        ? Component.translatable(page.entityNameKey())
                        : (living != null ? living.getName() : Component.literal(page.entityId()));
        drawScaledText(
                graphics, font, entityDisplayName, infoX + 4, y + 17, infoW - 8, MycelialUiPalette.TEXT_PRIMARY, true);

        if (living != null) {
            String hpText = "HP: " + Math.round(living.getMaxHealth()) + "  |  "
                    + String.format(Locale.ROOT, "%.1fm x %.1fm", living.getBbWidth(), living.getBbHeight());
            drawScaledText(
                    graphics,
                    font,
                    Component.literal(hpText),
                    infoX + 4,
                    y + 29,
                    infoW - 8,
                    MycelialUiPalette.STATUS_SUCCESS,
                    false);
        }
        drawScaledText(
                graphics,
                font,
                Component.literal(page.entityId()),
                infoX + 4,
                y + 40,
                infoW - 8,
                MycelialUiPalette.TEXT_MUTED,
                false);

        return y + boxH + 4;
    }

    /**
     * Renders scrollable markdown body text (with optional callout box chrome) and returns the resulting scroll state
     * {@code [maxScroll, clampedScrollOffset]}.
     */
    public int[] renderFormattedBodyText(
            GuiGraphics graphics,
            Font font,
            ResourceLocation atlas,
            CodexBookData.Page page,
            String type,
            int contentX,
            int textY,
            int contentW,
            int pageBottom,
            int currentScrollOffset) {
        boolean isCallout = "callout".equals(type);
        int accentArgb = CodexMarkdownFormatter.parseAccentColor(page.accentColor(), MycelialUiPalette.ACCENT_CYAN);
        int textX = isCallout ? contentX + 6 : contentX;
        int wrapW = isCallout ? contentW - 12 : contentW;

        String rawText = Component.translatable(page.textKey()).getString();
        Component styledBody = CodexMarkdownFormatter.parseMarkdownComponent(rawText);
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(styledBody, wrapW));

        int availH = Math.max(10, pageBottom - textY - (isCallout ? 6 : 0));
        int lineStep = 9;
        int visibleLines = Math.max(1, availH / lineStep);
        int maxTextScroll = Math.max(0, lines.size() - visibleLines);
        int clampedScroll = Mth.clamp(currentScrollOffset, 0, maxTextScroll);

        if (isCallout) {
            int boxH = Math.min(pageBottom - textY, Math.min(lines.size(), visibleLines) * lineStep + 10);
            int bgTint = (0x55 << 24) | ((accentArgb & 0xFEFEFE) >> 2);
            graphics.fill(contentX, textY, contentX + contentW, textY + boxH, bgTint);
            graphics.renderOutline(contentX, textY, contentW, boxH, accentArgb);
            graphics.fill(contentX, textY, contentX + 3, textY + boxH, accentArgb);
            textY += 5;
        }

        for (int i = 0; i < visibleLines && (i + clampedScroll) < lines.size(); i++) {
            graphics.drawString(
                    font,
                    lines.get(i + clampedScroll),
                    textX,
                    textY + i * lineStep,
                    MycelialUiPalette.TEXT_PRIMARY,
                    false);
        }

        if (maxTextScroll > 0) {
            int barX = contentX + contentW - 5;
            int barTop = textY;
            int barH = visibleLines * lineStep;
            graphics.blit(atlas, barX, barTop, 5, barH, 164, 228, 6, 24, 256, 256);
            int thumbH = Math.max(10, (barH * visibleLines) / lines.size());
            int thumbY = barTop + ((barH - thumbH) * clampedScroll) / maxTextScroll;
            graphics.blit(atlas, barX, thumbY, 5, thumbH, 172, 228, 6, 10, 256, 256);
        }
        return new int[] {maxTextScroll, clampedScroll};
    }

    @Nullable
    private LivingEntity getOrCreatePreviewEntity(@Nullable String entityId) {
        if (entityId == null) {
            return null;
        }
        if (this.entityPreviewCache.containsKey(entityId)) {
            return this.entityPreviewCache.get(entityId);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(entityId);
        if (rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
            try {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(rl);
                Entity created = type.create(mc.level);
                if (created instanceof LivingEntity living) {
                    living.yBodyRot = 210.0F;
                    living.setYRot(210.0F);
                    living.yHeadRot = 210.0F;
                    living.yHeadRotO = 210.0F;
                    this.entityPreviewCache.put(entityId, living);
                    return living;
                }
            } catch (Exception ex) {
                if (!this.loggedPreviewError) {
                    this.loggedPreviewError = true;
                    MycelialMind.LOGGER.debug("Failed to instantiate Codex preview entity {}", entityId, ex);
                }
            }
        }
        this.entityPreviewCache.put(entityId, null);
        return null;
    }

    private static ItemStack resolveSpawnEggOrFallback(String entityId) {
        ResourceLocation rl = ResourceLocation.tryParse(entityId + "_spawn_egg");
        if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) {
            return new ItemStack(BuiltInRegistries.ITEM.get(rl));
        }
        return new ItemStack(ModItems.BIO_SCANNER.get());
    }

    /**
     * Resolves an item ID (or matching spawn egg fallback) into an {@link ItemStack} icon.
     */
    public static ItemStack resolveItem(@Nullable String id) {
        if (id != null && !id.isBlank()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl != null) {
                if (BuiltInRegistries.ITEM.containsKey(rl)) {
                    Item item = BuiltInRegistries.ITEM.get(rl);
                    if (item != Items.AIR) {
                        return new ItemStack(item);
                    }
                }
                ResourceLocation eggRl = ResourceLocation.tryParse(id + "_spawn_egg");
                if (eggRl != null && BuiltInRegistries.ITEM.containsKey(eggRl)) {
                    return new ItemStack(BuiltInRegistries.ITEM.get(eggRl));
                }
            }
        }
        return new ItemStack(ModItems.MYCELIAL_CODEX.get());
    }

    private static void drawScaledText(
            GuiGraphics graphics, Font font, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        MycelialScreenDrawing.drawScaledText(graphics, font, text, x, y, maxWidth, color, shadow, 0.62F, 8, 3.5F);
    }
}
