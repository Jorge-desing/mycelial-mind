package com.alex.mycelialmind.client.screen;

import com.alex.mycelialmind.client.ClientUiAudio;
import com.alex.mycelialmind.hive.HiveCycleEngine;
import com.alex.mycelialmind.hive.HiveCycleMutator;
import com.alex.mycelialmind.network.ClientCycleCache;
import com.alex.mycelialmind.network.CycleProtocolActionPayload;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * Diegetic Post-Matriarch Cycle Protocol selection screen opened at the Matriarch Altar.
 * Lets the player configure 1..3 Mutators, launch or abort a Hive Cycle, and review records.
 */
public class CycleProtocolScreen extends Screen {
    private static final int PANEL_W = 336;
    private static final int PANEL_H = 228;
    private static final int CARD_W = 102;
    private static final int CARD_H = 44;

    private int selectedMask;
    private int focusedCard = 0;
    private Button actionButton;

    private boolean hasCampaignAccess() {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        return (player != null && player.getAbilities().instabuild)
                || com.alex.mycelialmind.network.ClientDiscoveryCache.hasCampaignGate(8)
                || com.alex.mycelialmind.network.ClientDiscoveryCache.hasCampaignEvidence(16);
    }

    public CycleProtocolScreen() {
        super(Component.translatable("screen.mycelialmind.cycle_protocol"));
        int initial = ClientCycleCache.getActiveMutatorMask();
        this.selectedMask = initial != 0 ? initial : HiveCycleMutator.HYPER_ADAPTATION.bitMask();
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        this.actionButton = this.addRenderableWidget(Button.builder(actionLabel(), btn -> onActionPressed())
                .bounds(left + 12, top + PANEL_H - 26, 176, 18)
                .build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> onClose())
                .bounds(left + PANEL_W - 88, top + PANEL_H - 26, 76, 18)
                .build());

        refreshActionButton();
    }

    private Component actionLabel() {
        if (ClientCycleCache.isCycleActive()) {
            return Component.translatable("gui.mycelialmind.cycle.abort", ClientCycleCache.getActiveCycleNumber());
        }
        return Component.translatable("gui.mycelialmind.cycle.start", ClientCycleCache.getActiveCycleNumber());
    }

    private void refreshActionButton() {
        if (this.actionButton == null) {
            return;
        }
        this.actionButton.setMessage(actionLabel());
        if (ClientCycleCache.isCycleActive()) {
            this.actionButton.active = true;
        } else {
            this.actionButton.active = ClientCycleCache.isUnlocked()
                    && hasCampaignAccess()
                    && HiveCycleEngine.isValidMutatorSelection(this.selectedMask);
        }
    }

    private void onActionPressed() {
        if (ClientCycleCache.isCycleActive()) {
            CycleProtocolActionPayload.sendToServer(CycleProtocolActionPayload.ACTION_ABORT, 0);
            playUiPing(0.85F);
            onClose();
            return;
        }
        if (HiveCycleEngine.isValidMutatorSelection(this.selectedMask)) {
            CycleProtocolActionPayload.sendToServer(CycleProtocolActionPayload.ACTION_START, this.selectedMask);
            playUiPing(1.30F);
            onClose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !ClientCycleCache.isCycleActive()) {
            int left = (this.width - PANEL_W) / 2;
            int top = (this.height - PANEL_H) / 2;
            int gridX = left + 10;
            int gridY = top + 66;
            HiveCycleMutator[] mutators = HiveCycleMutator.values();
            for (int i = 0; i < mutators.length; i++) {
                int col = i % 3;
                int row = i / 3;
                int cx = gridX + col * (CARD_W + 5);
                int cy = gridY + row * (CARD_H + 6);
                if (mouseX >= cx && mouseX < cx + CARD_W && mouseY >= cy && mouseY < cy + CARD_H) {
                    toggleMutator(mutators[i]);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        HiveCycleMutator[] mutators = HiveCycleMutator.values();
        if (!ClientCycleCache.isCycleActive()) {
            if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_6) {
                int idx = keyCode - GLFW.GLFW_KEY_1;
                if (idx >= 0 && idx < mutators.length) {
                    this.focusedCard = idx;
                    toggleMutator(mutators[idx]);
                    return true;
                }
            }
            if (keyCode == GLFW.GLFW_KEY_LEFT) {
                this.focusedCard = (this.focusedCard + mutators.length - 1) % mutators.length;
                playUiPing(1.02F);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT) {
                this.focusedCard = (this.focusedCard + 1) % mutators.length;
                playUiPing(1.02F);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN) {
                this.focusedCard = (this.focusedCard + 3) % mutators.length;
                playUiPing(1.02F);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_SPACE && this.focusedCard >= 0 && this.focusedCard < mutators.length) {
                toggleMutator(mutators[this.focusedCard]);
                return true;
            }
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                && this.actionButton != null
                && this.actionButton.active) {
            onActionPressed();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void toggleMutator(HiveCycleMutator mutator) {
        int bit = mutator.bitMask();
        if ((this.selectedMask & bit) != 0) {
            this.selectedMask &= ~bit;
            playUiPing(0.95F);
        } else if (HiveCycleMutator.countActive(this.selectedMask) < HiveCycleMutator.MAX_ACTIVE_MUTATORS) {
            this.selectedMask |= bit;
            playUiPing(1.20F);
        } else {
            playUiPing(0.65F);
        }
        refreshActionButton();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        refreshActionButton();

        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, MycelialUiPalette.SURFACE_BASE);
        graphics.renderOutline(
                left,
                top,
                PANEL_W,
                PANEL_H,
                ClientCycleCache.isCycleActive() ? MycelialUiPalette.STATUS_DANGER : MycelialUiPalette.BORDER_PANEL);
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(this.font, this.title, left + PANEL_W / 2, top + 8, MycelialUiPalette.ACCENT_AMBER);

        int infoX = left + 12;
        int infoY = top + 24;
        int infoW = PANEL_W - 24;

        Component statusLine;
        int statusColor;
        if (ClientCycleCache.isCycleActive()) {
            int mins = ClientCycleCache.getElapsedSeconds() / 60;
            int secs = ClientCycleCache.getElapsedSeconds() % 60;
            statusLine = Component.translatable(
                    "gui.mycelialmind.cycle.status_active",
                    ClientCycleCache.getActiveCycleNumber(),
                    mins,
                    secs,
                    ClientCycleCache.getCycleDeaths());
            statusColor = MycelialUiPalette.STATUS_DANGER;
        } else {
            statusLine = hasCampaignAccess()
                    ? Component.translatable(
                            "gui.mycelialmind.cycle.status_idle",
                            ClientCycleCache.getActiveCycleNumber(),
                            ClientCycleCache.getCompletedCycles())
                    : Component.translatable("message.mycelialmind.campaign_cycle_locked");
            statusColor = MycelialUiPalette.ACCENT_CYAN;
        }
        drawScaled(graphics, statusLine, infoX, infoY, infoW, statusColor);

        Component recordLine = ClientCycleCache.getBestScore() > 0
                ? Component.translatable(
                        "gui.mycelialmind.cycle.record_some",
                        ClientCycleCache.getBestScore(),
                        ClientCycleCache.getBestCycleNumber(),
                        ClientCycleCache.getLastCompletedGrade().isEmpty()
                                ? "-"
                                : ClientCycleCache.getLastCompletedGrade())
                : Component.translatable("gui.mycelialmind.cycle.record_none");
        graphics.drawString(this.font, recordLine, infoX, infoY + 13, MycelialUiPalette.TEXT_SECONDARY, true);
        graphics.fill(left + 10, top + 56, left + PANEL_W - 10, top + 57, MycelialUiPalette.DIVIDER_HAIRLINE);

        int gridX = left + 10;
        int gridY = top + 64;
        int displayMask =
                ClientCycleCache.isCycleActive() ? ClientCycleCache.getActiveMutatorMask() : this.selectedMask;
        HiveCycleMutator[] mutators = HiveCycleMutator.values();
        HiveCycleMutator hoveredMutator = null;
        int tooltipX = mouseX;
        int tooltipY = mouseY;
        for (int i = 0; i < mutators.length; i++) {
            HiveCycleMutator mut = mutators[i];
            int col = i % 3;
            int row = i / 3;
            int cx = gridX + col * (CARD_W + 5);
            int cy = gridY + row * (CARD_H + 6);
            boolean active = mut.isActiveIn(displayMask);
            boolean hovered = mouseX >= cx && mouseX < cx + CARD_W && mouseY >= cy && mouseY < cy + CARD_H;
            boolean focused = !ClientCycleCache.isCycleActive() && i == this.focusedCard;
            if (hovered) {
                hoveredMutator = mut;
                this.focusedCard = i;
            }

            int bg = active
                    ? MycelialUiPalette.SURFACE_ACTIVE
                    : (hovered ? MycelialUiPalette.SURFACE_HOVER : MycelialUiPalette.SURFACE_ELEVATED);
            int border = focused
                    ? MycelialUiPalette.BORDER_FOCUS
                    : (active
                            ? MycelialUiPalette.ACCENT_CYAN
                            : (hovered ? MycelialUiPalette.BORDER_HOVER : MycelialUiPalette.BORDER_SUBTLE));
            graphics.fill(cx, cy, cx + CARD_W, cy + CARD_H, bg);
            graphics.renderOutline(cx, cy, CARD_W, CARD_H, border);
            if (active) {
                graphics.fill(cx, cy, cx + 3, cy + CARD_H, MycelialUiPalette.ACCENT_CYAN);
            }

            String stateMark = active ? "[x] " : "[ ] ";
            Component title = Component.literal(stateMark).append(Component.translatable(mut.nameKey()));
            drawScaled(
                    graphics,
                    title,
                    cx + 6,
                    cy + 5,
                    CARD_W - 36,
                    active ? MycelialUiPalette.TEXT_PRIMARY : MycelialUiPalette.TEXT_SECONDARY);
            Component bonus = Component.literal("+" + mut.scoreBonusPct() + "%");
            int bw = this.font.width(bonus);
            graphics.drawString(this.font, bonus, cx + CARD_W - bw - 4, cy + 5, MycelialUiPalette.ACCENT_AMBER, true);

            List<FormattedCharSequence> descLines = this.font.split(Component.translatable(mut.descKey()), CARD_W - 10);
            for (int l = 0; l < descLines.size() && l < 3; l++) {
                graphics.drawString(
                        this.font, descLines.get(l), cx + 5, cy + 16 + l * 9, MycelialUiPalette.TEXT_MUTED, false);
            }
        }

        int activeCount = HiveCycleMutator.countActive(displayMask);
        double mult = HiveCycleEngine.computeScoreMultiplier(ClientCycleCache.getActiveCycleNumber(), displayMask);
        Component footer = Component.translatable(
                "gui.mycelialmind.cycle.selection_summary",
                activeCount,
                HiveCycleMutator.MAX_ACTIVE_MUTATORS,
                String.format("%.2fx", mult));
        graphics.drawString(
                this.font,
                footer,
                left + 12,
                top + PANEL_H - 42,
                HiveCycleEngine.isValidMutatorSelection(displayMask)
                        ? MycelialUiPalette.STATUS_SUCCESS
                        : MycelialUiPalette.STATUS_DANGER,
                true);

        if (hoveredMutator == null
                && !ClientCycleCache.isCycleActive()
                && this.focusedCard >= 0
                && this.focusedCard < mutators.length) {
            hoveredMutator = mutators[this.focusedCard];
            tooltipX = left + PANEL_W - 12;
            tooltipY = top + 64;
        }
        if (hoveredMutator != null) {
            boolean isSelected = hoveredMutator.isActiveIn(displayMask);
            String stateKey = ClientCycleCache.isCycleActive()
                    ? "gui.mycelialmind.cycle.tooltip_locked"
                    : (isSelected
                            ? "gui.mycelialmind.cycle.tooltip_selected"
                            : "gui.mycelialmind.cycle.tooltip_available");
            ChatFormatting stateColor = ClientCycleCache.isCycleActive()
                    ? ChatFormatting.GOLD
                    : (isSelected ? ChatFormatting.GREEN : ChatFormatting.GRAY);
            List<Component> tooltipLines = List.of(
                    Component.translatable(hoveredMutator.nameKey())
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.translatable(hoveredMutator.descKey()).withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.mycelialmind.cycle.tooltip_bonus", hoveredMutator.scoreBonusPct())
                            .withStyle(ChatFormatting.YELLOW),
                    Component.translatable(stateKey).withStyle(stateColor));
            graphics.renderTooltip(this.font, tooltipLines, Optional.empty(), tooltipX, tooltipY);
        }
    }

    private void drawScaled(GuiGraphics graphics, Component text, int x, int y, int maxW, int color) {
        MycelialScreenDrawing.drawScaledText(graphics, this.font, text, x, y, maxW, color, true, 0.65F, 4, 0.0F);
    }

    private static void playUiPing(float pitch) {
        ClientUiAudio.playReticleCue(pitch, 0.75F);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
