package com.aetherteam.aether.client.gui.component.inventory;

import com.aetherteam.aether.client.gui.screen.inventory.AetherAccessoriesScreen;
import com.aetherteam.aether.mixin.mixins.client.accessor.AbstractContainerScreenAccessor;
import com.aetherteam.aether.network.packet.serverbound.OpenAccessoriesPacket;
import com.aetherteam.aether.network.packet.serverbound.OpenInventoryPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.aetherteam.aether.network.PacketDistributor;

/**
 * Opens the {@link AetherAccessoriesScreen} instead.
 */
public class AccessoryButton extends ImageButton {
    private final AbstractContainerScreen<?> parentScreen;

    public AccessoryButton(AbstractContainerScreen<?> parentScreen, int x, int y, WidgetSprites sprites) {
        super(x, y, 12, 8, sprites,
                (button) -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    Player player = minecraft.player;
                    if (player != null) {
                        ItemStack stack = player.containerMenu.getCarried();
                        player.containerMenu.setCarried(ItemStack.EMPTY);

                        if (parentScreen instanceof AetherAccessoriesScreen) {
                            player.containerMenu = player.inventoryMenu;
                            minecraft.setScreen(new InventoryScreen(player));
                            player.inventoryMenu.setCarried(stack);
                            PacketDistributor.sendToServer(new OpenInventoryPacket());
                        } else {
                            PacketDistributor.sendToServer(new OpenAccessoriesPacket(stack));
                        }
                    }
                }, Component.translatable(parentScreen instanceof AetherAccessoriesScreen
                        ? "gui.aether.accessories.back" : "gui.aether.accessories.open"));
        this.parentScreen = parentScreen;
        this.setTooltip(Tooltip.create(this.getMessage()));
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.nextStratum();
        super.extractContents(graphics, mouseX, mouseY, partialTick);
    }

    private boolean occupied(int x, int y) {
        var bounds = new ScreenRectangle(x, y, getWidth(), getHeight());
        for (var child : parentScreen.children()) {
            if (child != this && child instanceof AbstractWidget widget && widget.visible
                    && bounds.overlaps(widget.getRectangle())) return true;
        }
        return false;
    }

    public void updateButtonState() {
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) this.parentScreen;
        Tuple<Integer, Integer> offsets = AetherAccessoriesScreen.getButtonOffset(this.parentScreen);
        int left = accessor.aether$getLeftPos();
        int top = accessor.aether$getTopPos();
        int x = left + offsets.getA();
        int y = top + offsets.getB();
        // Respect configured positions unless another widget (e.g. Curios) occupies the same corner.
        boolean creative = parentScreen instanceof CreativeModeInventoryScreen;
        if ((creative || parentScreen instanceof InventoryScreen) && occupied(x, y)) {
            int right = left + (creative ? 92 : 62);
            int bottom = top + (creative ? 40 : 68);
            int upper = top + (creative ? 7 : 9);
            if (!occupied(right, bottom)) {
                x = right;
                y = bottom;
            } else if (!occupied(right, upper)) {
                x = right;
                y = upper;
            }
        }
        this.setPosition(x, y);
        if (this.parentScreen instanceof CreativeModeInventoryScreen screen) {
            boolean isInventoryTab = screen.isInventoryOpen();
            this.active = isInventoryTab;
            this.visible = isInventoryTab;
        } else if (this.parentScreen instanceof AetherAccessoriesScreen screen) {
            boolean hasButton = screen.getMenu().hasButton;
            this.active = hasButton;
            this.visible = hasButton;
        } else {
            this.active = true;
            this.visible = true;
        }
    }
}
