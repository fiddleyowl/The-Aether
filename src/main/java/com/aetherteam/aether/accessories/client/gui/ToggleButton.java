package com.aetherteam.aether.accessories.client.gui;

import com.aetherteam.aether.accessories.api.menu.AccessoriesBasedSlot;
import com.aetherteam.aether.accessories.networking.AccessoriesNetworking;
import com.aetherteam.aether.accessories.networking.server.ToggleAccessoryRenderPacket;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public class ToggleButton extends Button {
    private final AccessoriesBasedSlot slot;
    private boolean shown;

    public ToggleButton(AccessoriesBasedSlot slot) {
        super(0, 0, 5, 5, Component.empty(), (button) -> {
            boolean shouldRender = !slot.shouldRender();
            slot.setRender(shouldRender);
            AccessoriesNetworking.sendToServer(new ToggleAccessoryRenderPacket(slot.slotName(), slot.slotIndex(), shouldRender));
        }, DEFAULT_NARRATION);
        this.slot = slot;
        this.visible = this.active = false;
        this.updateLabel();
    }

    public void updateState(int left, int top, boolean covered) {
        setPosition(left + slot.x + 13, top + slot.y - 2);
        visible = active = !covered && slot.isActive() && slot.hasItem();
        if (shown != slot.shouldRender()) updateLabel();
    }

    private void updateLabel() {
        shown = slot.shouldRender();
        setMessage(Component.translatable(shown ? "gui.aether.accessories.hide" : "gui.aether.accessories.show"));
        setTooltip(Tooltip.create(getMessage()));
    }

    public AccessoriesBasedSlot slot() {
        return this.slot;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTicks) {
        int x = getX(), y = getY();
        guiGraphics.fill(x, y, x + 5, y + 5, isHoveredOrFocused() ? 0xFFFFD65B : 0xFF353535);
        guiGraphics.fill(x + 1, y + 1, x + 4, y + 4, shown ? 0xFFF1F1F1 : 0xFF777777);
        if (!shown) guiGraphics.fill(x + 1, y + 2, x + 4, y + 3, 0xFF252525);
    }
}
