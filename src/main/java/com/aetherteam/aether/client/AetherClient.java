package com.aetherteam.aether.client;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.AetherConfig;
import com.aetherteam.aether.client.event.hooks.AudioHooks;
import com.aetherteam.aether.client.event.hooks.CapabilityClientHooks;
import com.aetherteam.aether.client.event.hooks.GuiHooks;
import com.aetherteam.aether.client.event.hooks.LevelClientHooks;
import com.aetherteam.aether.client.event.hooks.MenuHooks;
import com.aetherteam.aether.client.gui.component.inventory.AccessoryButton;
import com.aetherteam.aether.client.gui.screen.inventory.*;
import com.aetherteam.aether.client.gui.screen.menu.AetherReceivingLevelScreen;
import com.aetherteam.aether.client.particle.AetherParticleFactories;
import com.aetherteam.aether.client.renderer.AetherOverlays;
import com.aetherteam.aether.client.renderer.AetherRenderers;
import com.aetherteam.aether.client.renderer.accessory.state.AvatarAccessories;
import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.aetherteam.aether.event.hooks.AbilityHooks;
import com.aetherteam.aether.event.hooks.EntityHooks;
import com.aetherteam.aether.event.hooks.ItemHooks;
import com.aetherteam.aether.internal.event.listeners.TooltipListeners;
import com.aetherteam.aether.inventory.menu.AetherAccessoriesMenu;
import com.aetherteam.aether.inventory.menu.AetherMenuTypes;
import com.aetherteam.aether.inventory.menu.LoreBookMenu;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.network.AetherNetworkingClient;
import com.aetherteam.aether.perk.CustomizationsOptions;
import com.aetherteam.aether.recipe.book.AetherRecipeBookCategories;
import com.google.common.reflect.Reflection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

@Mod(value = Aether.MODID, dist = Dist.CLIENT)
public final class AetherClient {
    public static final Map<Predicate<ItemStack>, Identifier> CAPE_SECRETS = new HashMap<>();
    private static boolean tipsModLoaded;

    public AetherClient(IEventBus bus) {
        tipsModLoaded = ModList.get().isLoaded("tipsmod");

        bus.addListener(AetherClient::clientSetup);
        bus.addListener((RegisterConditionalItemModelPropertyEvent event) ->
                event.register(Identifier.fromNamespaceAndPath(Aether.MODID, "named"), NamedItemProperty.CODEC));
        bus.addListener(AetherClient::registerMenuScreens);
        bus.addListener(AetherClient::registerRecipeBookSearchCategories);
        bus.addListener((RegisterDimensionTransitionScreenEvent event) -> {
            event.registerIncomingEffect(AetherDimensions.AETHER_LEVEL, AetherReceivingLevelScreen::new);
            event.registerOutgoingEffect(AetherDimensions.AETHER_LEVEL, AetherReceivingLevelScreen::new);
        });
        bus.addListener(AetherKeys::registerKeyMappings);
        bus.addListener(AetherNetworkingClient::registerClient);
        bus.addListener(AetherColorResolvers::registerBlockColor);
        bus.addListener(AetherParticleFactories::registerParticleFactories);
        bus.addListener(AetherOverlays::registerOverlays);
        bus.addListener(AetherRenderers::registerEntityRenderers);
        bus.addListener(AetherRenderers::registerLayerDefinitions);
        bus.addListener(AetherRenderers::addEntityLayers);
        bus.addListener((RegisterRenderStateModifiersEvent event) -> event.registerAvatarEntityModifier(new AvatarAccessories()));

        IEventBus gameBus = NeoForge.EVENT_BUS;
        gameBus.addListener(AetherClient::configureScreen);
        gameBus.addListener(AetherClient::positionAccessoryButton);
        gameBus.addListener(AetherClient::renderScreenOverlay);
        gameBus.addListener(AetherClient::renderBossBar);
        gameBus.addListener(AetherClient::clientTick);
        gameBus.addListener(AetherClient::logout);
        gameBus.addListener(AetherClient::renderDungeonBlockOverlays);
        gameBus.addListener((ExtractLevelRenderStateEvent event) -> {
            if (event.getLevel().dimension().equals(AetherDimensions.AETHER_LEVEL) && AetherConfig.CLIENT.disable_clouds.get()) {
                event.getRenderState().cloudColor = 0;
            }
        });
        gameBus.addListener((ClientPlayerNetworkEvent.Clone event) -> AudioHooks.stop());
        gameBus.addListener((MovementInputUpdateEvent event) -> CapabilityClientHooks.AetherPlayerHooks.movementInput(event.getEntity(), event.getInput()));
        gameBus.addListener((ItemTooltipEvent event) -> ItemHooks.addDungeonTooltips(event.getToolTip(), event.getItemStack(), event.getFlags()));
        gameBus.addListener(EventPriority.LOW, TooltipListeners::onTooltipCreationLowPriority);
        gameBus.addListener((ScreenEvent.KeyPressed.Pre event) -> {
            if (event.getScreen() instanceof AbstractContainerScreen<?> container && !AetherConfig.CLIENT.disable_accessory_button.get()
                    && AetherKeys.OPEN_ACCESSORY_INVENTORY.matches(event.getKeyEvent())) {
                container.onClose();
                event.setCanceled(true);
            }
        });
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            Reflection.initialize(CustomizationsOptions.class);
            AetherAtlases.registerTreasureChestAtlases();
            registerItemModelProperties();
            registerTooltipOverrides();
            registerLoreOverrides();
        });
    }

    private static void registerRecipeBookSearchCategories(RegisterRecipeBookSearchCategoriesEvent event) {
        event.register(AetherRecipeBookCategories.ENCHANTING_SEARCH,
                AetherRecipeBookCategories.ENCHANTING_FOOD.get(), AetherRecipeBookCategories.ENCHANTING_BLOCKS.get(),
                AetherRecipeBookCategories.ENCHANTING_MISC.get(), AetherRecipeBookCategories.ENCHANTING_REPAIR.get());
        event.register(AetherRecipeBookCategories.FREEZABLE_SEARCH,
                AetherRecipeBookCategories.FREEZABLE_BLOCKS.get(), AetherRecipeBookCategories.FREEZABLE_MISC.get());
        event.register(AetherRecipeBookCategories.INCUBATION_SEARCH, AetherRecipeBookCategories.INCUBATION_MISC.get());
    }

    private static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.<AetherAccessoriesMenu, AetherAccessoriesScreen>register(AetherMenuTypes.ACCESSORIES.get(), AetherAccessoriesScreen::new);
        event.register(AetherMenuTypes.BOOK_OF_LORE.get(), LoreBookScreen::new);
        event.register(AetherMenuTypes.ALTAR.get(), AltarScreen::new);
        event.register(AetherMenuTypes.FREEZER.get(), FreezerScreen::new);
        event.register(AetherMenuTypes.INCUBATOR.get(), IncubatorScreen::new);
    }

    public static void registerItemModelProperties() {
        CAPE_SECRETS.put((stack) -> stack.getHoverName().getString().equalsIgnoreCase("swuff_'s cape"), Identifier.fromNamespaceAndPath(Aether.MODID, "textures/models/accessory/capes/swuff_accessory.png"));
    }

    public static void registerTooltipOverrides() {
        registerHealingGummySwetOverride(AetherItems.BLUE_GUMMY_SWET.get().builtInRegistryHolder());
        registerHealingGummySwetOverride(AetherItems.GOLDEN_GUMMY_SWET.get().builtInRegistryHolder());
        registerLifeShardOverride();
    }

    private static void registerHealingGummySwetOverride(net.minecraft.core.Holder.Reference<net.minecraft.world.item.Item> itemHolder) {
        TooltipListeners.PREDICATES.put(itemHolder, (player, stack, components, context, component) -> {
            if (AetherConfig.SERVER.healing_gummy_swets.get() && component.getContents() instanceof TranslatableContents contents && contents.getKey().endsWith(".1")) {
                return Component.translatable(contents.getKey() + ".health");
            }
            return component;
        });
    }

    private static void registerLifeShardOverride() {
        TooltipListeners.PREDICATES.put(AetherItems.LIFE_SHARD.get().builtInRegistryHolder(), (player, stack, components, context, component) -> {
            if (component.getContents() instanceof TranslatableContents contents && contents.getKey().endsWith(".1")) {
                return Component.translatable(contents.getKey(), AetherConfig.SERVER.maximum_life_shards.get());
            }
            return component;
        });
    }

    /**
     * Applies a unique lore entry in the Book of Lore for the Hammer of Jeb Easter Egg item texture.
     */
    public static void registerLoreOverrides() {
        LoreBookMenu.addLoreEntryOverride(registryAccess -> stack -> stack.is(AetherItems.HAMMER_OF_KINGBDOGZ.get()) && stack.getHoverName().getString().equalsIgnoreCase("hammer of jeb"), "lore.item.aether.hammer_of_jeb");
        LoreBookMenu.addLoreEntryOverride(registryAccess -> stack -> ItemStack.isSameItemSameComponents(stack, AetherItems.createSwetBannerItemStack(registryAccess.lookupOrThrow(Registries.BANNER_PATTERN))), "lore.item.aether.swet_banner");
    }

    private static void clientTick(ClientTickEvent.Post event) {
        AudioHooks.tick();
        GuiHooks.handlePatreonRefreshRebound();
        var player = Minecraft.getInstance().player;
        if (player != null) {
            CapabilityClientHooks.AetherPlayerHooks.tickInput(player);
            EntityHooks.launchMount(player);
            GuiHooks.openAccessoryMenu();
        }
    }

    private static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        AudioHooks.stop();
        GuiHooks.BOSS_EVENTS.clear();
        AbilityHooks.ToolHooks.resetDebuffToolsState();
    }

    private static void renderDungeonBlockOverlays(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        Minecraft client = Minecraft.getInstance();
        LevelClientHooks.renderDungeonBlockOverlays(event.getPoseStack(), event.getLevelRenderState().cameraRenderState, client);
    }

    private static void renderBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (GuiHooks.isAetherBossBar(event.getBossEvent().getId())
                && GuiHooks.drawBossHealthBar(event.getGuiGraphics(), event.getX(), event.getY(), event.getBossEvent())) {
            event.setIncrement(event.getIncrement() + 12);
            event.setCanceled(true);
        }
    }

    private static void positionAccessoryButton(ScreenEvent.Render.Background event) {
        for (var widget : event.getScreen().children()) {
            if (widget instanceof AccessoryButton accessoryButton) {
                accessoryButton.updateButtonState();
            }
        }
    }

    private static void renderScreenOverlay(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!tipsModLoaded) {
            GuiHooks.drawTrivia(screen, event.getGuiGraphics());
        }
        GuiHooks.drawAetherTravelMessage(screen, event.getGuiGraphics());
    }

    private static void configureScreen(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof TitleScreen titleScreen) {
            MenuHooks.setCustomSplashText(titleScreen);
        }
        if (GuiHooks.isAccessoryButtonEnabled()) {
            var button = GuiHooks.setupAccessoryButton(screen, AetherAccessoriesScreen.getButtonOffset(screen));
            if (button != null) {
                event.addListener(button);
            }
        } else {
            GridLayout layout = GuiHooks.setupPerksButtons(screen);
            if (layout != null) {
                layout.visitWidgets(event::addListener);
            }
        }
    }

    /**
     * Used to work around a classloading crash on the server.
     */
    public static void setToSunAltarScreen(Component name, int timeScale) {
        Minecraft.getInstance().setScreen(new SunAltarScreen(name, timeScale));
    }
}
