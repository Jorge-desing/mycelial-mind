package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.client.ClientUiAudio;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.menu.SynapticBenchMenu;
import com.alex.mycelialmind.network.ClientDiscoveryCache;
import com.alex.mycelialmind.util.MycelialText;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Clean procedural biotechnology GUI for the Synaptic Research Bench.
 */
public class SynapticBenchScreen extends AbstractContainerScreen<SynapticBenchMenu> {
    private static final int BADGE_REL_X = 154;
    private static final int BADGE_REL_Y = 6;
    private static final int BADGE_W = 14;
    private static final int BADGE_H = 12;

    private boolean wasOutputReady = false;
    private Button helpButton;
    private Button tierButton;

    public SynapticBenchScreen(SynapticBenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        this.helpButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.mycelialmind.bench.help_button"),
                        btn -> ClientUiAudio.playTabClick())
                .bounds(this.leftPos + BADGE_REL_X, this.topPos + BADGE_REL_Y, BADGE_W, BADGE_H)
                .build());
        this.helpButton.setAlpha(0.0F);
        this.tierButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.mycelialmind.bench.tier", this.menu.getEffectiveLabTier()),
                        btn -> ClientUiAudio.playTabClick())
                .bounds(this.leftPos + 6, this.topPos + 20, 22, 11)
                .build());
        this.tierButton.setAlpha(0.0F);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean ready = !this.menu
                .getSlot(SynapticBenchBlockEntity.SLOT_OUTPUT)
                .getItem()
                .isEmpty();
        if (ready && !this.wasOutputReady) {
            ClientUiAudio.playActionConfirm();
        }
        this.wasOutputReady = ready;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        graphics.fill(x, y, x + imageWidth, y + imageHeight, MycelialUiPalette.SURFACE_BASE);
        graphics.renderOutline(x, y, imageWidth, imageHeight, MycelialUiPalette.BORDER_PANEL);

        graphics.fill(x + 4, y + 19, x + imageWidth - 4, y + 69, MycelialUiPalette.SURFACE_ELEVATED);
        graphics.fill(x + 4, y + 69, x + imageWidth - 4, y + 70, MycelialUiPalette.DIVIDER_HAIRLINE);

        boolean hoverBadge =
                isHoveringBadge(mouseX, mouseY) || (this.helpButton != null && this.helpButton.isFocused());
        graphics.fill(
                x + BADGE_REL_X,
                y + BADGE_REL_Y,
                x + BADGE_REL_X + BADGE_W,
                y + BADGE_REL_Y + BADGE_H,
                hoverBadge ? MycelialUiPalette.SURFACE_ACTIVE : MycelialUiPalette.SURFACE_ELEVATED);
        graphics.renderOutline(
                x + BADGE_REL_X,
                y + BADGE_REL_Y,
                BADGE_W,
                BADGE_H,
                this.helpButton != null && this.helpButton.isFocused()
                        ? MycelialUiPalette.BORDER_FOCUS
                        : (hoverBadge ? MycelialUiPalette.ACCENT_CYAN : MycelialUiPalette.BORDER_SUBTLE));

        if (this.tierButton != null && this.tierButton.isFocused()) {
            graphics.renderOutline(x + 6, y + 20, 22, 11, MycelialUiPalette.BORDER_FOCUS);
        }

        drawSlotBox(graphics, x + 33, y + 33, MycelialUiPalette.BORDER_PANEL);
        drawSlotBox(graphics, x + 55, y + 33, MycelialUiPalette.BORDER_PANEL);
        drawSlotBox(graphics, x + 77, y + 33, MycelialUiPalette.BORDER_PANEL);

        graphics.drawString(this.font, "=>", x + 103, y + 38, MycelialUiPalette.ACCENT_CYAN, true);

        boolean ready = !this.menu
                .getSlot(SynapticBenchBlockEntity.SLOT_OUTPUT)
                .getItem()
                .isEmpty();
        int outOutline = ready ? MycelialUiPalette.STATUS_SUCCESS : MycelialUiPalette.ACCENT_CYAN;
        if (ready && !MycelialClientConfig.isReducedUiMotion()) {
            float pulse = 0.5F + 0.5F * (float) Math.sin((System.currentTimeMillis() % 4000L) * 0.008F);
            int g = 215 + Math.round(40 * pulse);
            outOutline = 0xFF000000 | (120 << 16) | (g << 8) | 255;
        }
        drawSlotBox(graphics, x + 129, y + 33, outOutline);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(graphics, x + 7 + col * 18, y + 83 + row * 18, MycelialUiPalette.BORDER_SUBTLE);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBox(graphics, x + 7 + col * 18, y + 141, MycelialUiPalette.BORDER_SUBTLE);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int titleW = this.font.width(this.title);
        if (titleW > 142) {
            float scale = 142.0F / titleW;
            graphics.pose().pushPose();
            graphics.pose().translate(8, 6, 0);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(this.font, this.title, 0, 0, MycelialUiPalette.TEXT_PRIMARY, false);
            graphics.pose().popPose();
        } else {
            graphics.drawString(this.font, this.title, 8, 6, MycelialUiPalette.TEXT_PRIMARY, false);
        }
        graphics.drawCenteredString(
                this.font, "?", BADGE_REL_X + BADGE_W / 2, BADGE_REL_Y + 2, MycelialUiPalette.ACCENT_CYAN);
        drawScaledLabel(
                graphics,
                Component.translatable("gui.mycelialmind.bench.tier", this.menu.getEffectiveLabTier()),
                8,
                22,
                18,
                MycelialUiPalette.ACCENT_AMBER);
        drawScaledLabel(
                graphics,
                Component.translatable("gui.mycelialmind.bench.slots_header"),
                28,
                22,
                86,
                MycelialUiPalette.TEXT_SECONDARY);
        drawScaledLabel(
                graphics,
                Component.translatable("gui.mycelialmind.bench.output_header"),
                129,
                22,
                40,
                MycelialUiPalette.ACCENT_CYAN);

        ItemStack out = this.menu.getSlot(SynapticBenchBlockEntity.SLOT_OUTPUT).getItem();
        HiveProgressionTier blockedAct =
                out.isEmpty() ? this.menu.getBlockedAct(ClientDiscoveryCache.getEffectiveActTier()) : null;
        Component status;
        int statusColor;
        if (!out.isEmpty()) {
            status = Component.translatable("gui.mycelialmind.bench.ready", out.getHoverName());
            statusColor = MycelialUiPalette.STATUS_SUCCESS;
        } else if (blockedAct != null) {
            status = Component.translatable(
                    "gui.mycelialmind.bench.requires_act",
                    blockedAct.actNumber(),
                    MycelialText.progressionTier(blockedAct));
            statusColor = MycelialUiPalette.STATUS_WARNING;
        } else {
            status = Component.translatable("gui.mycelialmind.bench.awaiting");
            statusColor = MycelialUiPalette.TEXT_MUTED;
        }
        int statusW = this.font.width(status);
        if (statusW > 160) {
            float scale = 160.0F / statusW;
            graphics.pose().pushPose();
            graphics.pose().translate(8, 57, 0);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(this.font, status, 0, 0, statusColor, false);
            graphics.pose().popPose();
        } else {
            graphics.drawString(this.font, status, 8, 57, statusColor, false);
        }

        graphics.drawString(this.font, this.playerInventoryTitle, 8, 72, MycelialUiPalette.TEXT_MUTED, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        boolean showHelp = isHoveringBadge(mouseX, mouseY) || (this.helpButton != null && this.helpButton.isFocused());
        boolean showTier =
                isHoveringLabTier(mouseX, mouseY) || (this.tierButton != null && this.tierButton.isFocused());
        int tipX = isHoveringBadge(mouseX, mouseY) || isHoveringLabTier(mouseX, mouseY)
                ? mouseX
                : this.leftPos + BADGE_REL_X;
        int tipY = isHoveringBadge(mouseX, mouseY) || isHoveringLabTier(mouseX, mouseY) ? mouseY : this.topPos + 24;
        if (showHelp) {
            List<Component> lines = List.of(
                    Component.translatable("tooltip.mycelialmind.bench.formulas.title")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.translatable("tooltip.mycelialmind.bench.formulas.r1")
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("tooltip.mycelialmind.bench.formulas.r2")
                            .withStyle(ChatFormatting.YELLOW),
                    Component.translatable("tooltip.mycelialmind.bench.formulas.r3")
                            .withStyle(ChatFormatting.GREEN),
                    Component.translatable("tooltip.mycelialmind.bench.formulas.r4")
                            .withStyle(ChatFormatting.GOLD),
                    Component.translatable("tooltip.mycelialmind.bench.formulas.bloom")
                            .withStyle(ChatFormatting.GREEN));
            graphics.renderTooltip(this.font, lines, Optional.empty(), tipX, tipY);
        } else if (showTier) {
            int tier = this.menu.getLabTier();
            String nextKey = tier == 1
                    ? "tooltip.mycelialmind.bench.upgrade_t2"
                    : (tier == 2 ? "tooltip.mycelialmind.bench.upgrade_t3" : "tooltip.mycelialmind.bench.upgrade_max");
            List<Component> lines = List.of(
                    Component.translatable("tooltip.mycelialmind.bench.tier_title", tier)
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.translatable(nextKey).withStyle(ChatFormatting.AQUA),
                    Component.translatable("tooltip.mycelialmind.bench.tier_bonus")
                            .withStyle(ChatFormatting.GRAY));
            graphics.renderTooltip(this.font, lines, Optional.empty(), tipX, tipY);
        } else if (isHoveringStatus(mouseX, mouseY)
                && this.menu.getBlockedAct(ClientDiscoveryCache.getEffectiveActTier()) != null) {
            HiveProgressionTier blocked = this.menu.getBlockedAct(ClientDiscoveryCache.getEffectiveActTier());
            String actHintKey = "tooltip.mycelialmind.bench.act_hint." + blocked.actNumber();
            List<Component> lines = List.of(
                    Component.translatable(
                                    "gui.mycelialmind.bench.requires_act",
                                    blocked.actNumber(),
                                    MycelialText.progressionTier(blocked))
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.translatable(actHintKey).withStyle(ChatFormatting.LIGHT_PURPLE));
            graphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
        } else {
            this.renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()) {
            String key =
                    switch (this.hoveredSlot.index) {
                        case SynapticBenchBlockEntity.SLOT_SAMPLE -> "tooltip.mycelialmind.bench.slot0";
                        case SynapticBenchBlockEntity.SLOT_BIOMASS -> "tooltip.mycelialmind.bench.slot1";
                        case SynapticBenchBlockEntity.SLOT_CATALYST -> "tooltip.mycelialmind.bench.slot2";
                        default -> null;
                    };
            if (key != null) {
                graphics.renderTooltip(
                        this.font, Component.translatable(key).withStyle(ChatFormatting.GRAY), mouseX, mouseY);
            }
        }
    }

    private void drawScaledLabel(GuiGraphics graphics, Component label, int x, int y, int maxWidth, int color) {
        MycelialScreenDrawing.drawScaledText(graphics, this.font, label, x, y, maxWidth, color, false);
    }

    private boolean isHoveringBadge(int mouseX, int mouseY) {
        int bx = this.leftPos + BADGE_REL_X;
        int by = this.topPos + BADGE_REL_Y;
        return mouseX >= bx && mouseX < bx + BADGE_W && mouseY >= by && mouseY < by + BADGE_H;
    }

    private boolean isHoveringLabTier(int mouseX, int mouseY) {
        int tx = this.leftPos + 6;
        int ty = this.topPos + 20;
        return mouseX >= tx && mouseX < tx + 24 && mouseY >= ty && mouseY < ty + 12;
    }

    private boolean isHoveringStatus(int mouseX, int mouseY) {
        int sx = this.leftPos + 6;
        int sy = this.topPos + 55;
        return mouseX >= sx && mouseX < sx + 164 && mouseY >= sy && mouseY < sy + 12;
    }

    private static void drawSlotBox(GuiGraphics graphics, int x, int y, int borderColor) {
        graphics.fill(x, y, x + 18, y + 18, MycelialUiPalette.SURFACE_SLOT);
        graphics.renderOutline(x, y, 18, 18, borderColor);
    }
}
