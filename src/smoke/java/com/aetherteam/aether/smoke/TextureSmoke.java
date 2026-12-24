package com.aetherteam.aether.smoke;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.accessories.api.AccessoriesCapability;
import com.aetherteam.aether.client.AetherAtlases;
import com.aetherteam.aether.client.renderer.entity.state.MoaRenderState;
import com.aetherteam.aether.data.resources.registries.AetherMoaTypes;
import com.aetherteam.aether.entity.AetherEntityTypes;
import com.aetherteam.aether.entity.passive.Moa;
import com.aetherteam.aether.inventory.AetherAccessorySlots;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.accessories.cape.CapeItem;
import com.aetherteam.aether.item.accessories.gloves.GlovesItem;
import com.aetherteam.aether.item.accessories.pendant.PendantItem;
import com.aetherteam.aether.item.base.ArmorItem;
import com.aetherteam.aether.mixin.AetherClientMixinHooks;
import com.aetherteam.aether.mixin.AetherMixinHooks;
import com.aetherteam.aether.perk.types.MoaSkins;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.RenderShape;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Inspect the loaded client models and atlases, including sprites generated at stitch time. */
final class TextureSmoke {
    private final Minecraft mc;
    private final Set<String> missing = new LinkedHashSet<>();
    private final RandomSource random = RandomSource.create(26012L);

    private TextureSmoke(Minecraft mc) {
        this.mc = mc;
    }

    static void verify(Minecraft mc) {
        var check = new TextureSmoke(mc);
        check.items();
        check.alternateModels();
        check.blocks();
        check.gui();
        check.moa();
        if (!check.missing.isEmpty()) throw new AssertionError("Missing Aether assets: " + check.missing);
    }

    private void texture(Identifier path) {
        if (path == null || mc.getResourceManager().getResource(path).isEmpty()) missing.add("texture " + path);
    }

    private void sprite(TextureAtlasSprite sprite, Object source) {
        if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) missing.add("sprite for " + source);
    }

    private void quads(List<BakedQuad> quads, Object source) {
        for (var quad : quads) sprite(quad.materialInfo().sprite(), source);
    }

    private void blocks() {
        var models = mc.getModelManager().getBlockStateModelSet();
        var parts = new ArrayList<BlockStateModelPart>();
        int blocks = 0, states = 0;
        for (var block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Aether.MODID)) continue;
            blocks++;
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (state.getRenderShape() != RenderShape.MODEL) continue;
                states++;
                var model = models.get(state);
                if (model == models.missingModel()) missing.add("block model " + block);
                sprite(model.particleMaterial(mc.level, BlockPos.ZERO, state).sprite(), block);
                parts.clear();
                model.collectParts(mc.level, BlockPos.ZERO, state, random, parts);
                for (var part : parts) {
                    quads(part.getQuads(null), block);
                    for (var face : Direction.values()) quads(part.getQuads(face), block);
                }
            }
        }
        Aether.LOGGER.info("Inspected {} blocks and {} model states", blocks, states);
    }

    private static final class ItemLayers extends ItemStackRenderState {
        private final List<LayerRenderState> active = new ArrayList<>();

        @Override public LayerRenderState newLayer() {
            var layer = super.newLayer();
            active.add(layer);
            return layer;
        }
    }

    private Set<Identifier> itemSprites(ItemStack stack, LivingEntity owner) {
        var layers = new ItemLayers();
        mc.getItemModelResolver().updateForLiving(layers, stack, ItemDisplayContext.GUI, owner);
        if (layers.isEmpty()) missing.add("empty item " + stack);
        var names = new LinkedHashSet<Identifier>();
        for (var layer : layers.active) {
            for (var quad : layer.prepareQuadList()) {
                var sprite = quad.materialInfo().sprite();
                sprite(sprite, stack);
                names.add(sprite.contents().name());
            }
        }
        var particle = layers.pickParticleMaterial(random);
        if (particle != null) sprite(particle.sprite(), stack);
        return names;
    }

    private void items() {
        int items = 0, armor = 0, trims = 0;
        var capes = new ArrayList<ItemStack>();
        var registries = mc.level.registryAccess();
        var pattern = registries.getOrThrow(TrimPatterns.SENTRY);
        var materials = registries.lookupOrThrow(Registries.TRIM_MATERIAL).listElements().toList();
        for (var item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(Aether.MODID)) continue;
            items++;
            var stack = item.getDefaultInstance();
            if (mc.getModelManager().getItemModel(id) instanceof MissingItemModel) missing.add("item model " + id);
            var ordinary = itemSprites(stack, mc.player);
            if (item instanceof ArmorItem) {
                armor++;
                equipment(stack);
            }
            if (stack.is(ItemTags.TRIMMABLE_ARMOR)) {
                for (var material : materials) {
                    var trimmed = stack.copy();
                    var trim = new ArmorTrim(material, pattern);
                    trimmed.set(DataComponents.TRIM, trim);
                    var sprites = itemSprites(trimmed, mc.player);
                    if (sprites.equals(ordinary)) missing.add("trim icon " + id + " with " + material.key().identifier());
                    if (item instanceof GlovesItem gloves) {
                        sprite(AetherClientMixinHooks.getHumanoidArmorTrimSprite(trimmed, gloves), id);
                    } else {
                        var equip = trimmed.get(DataComponents.EQUIPPABLE);
                        var spriteId = trim.layerAssetId(layer(equip.slot()).trimAssetPrefix(), equip.assetId().orElseThrow());
                        sprite(mc.getAtlasManager().getAtlasOrThrow(AtlasIds.ARMOR_TRIMS).getSprite(spriteId), spriteId);
                    }
                    trims++;
                }
            }
            if (item instanceof CapeItem) capes.add(stack);
            if (item instanceof GlovesItem gloves) texture(gloves.getGlovesTexture());
            if (item instanceof PendantItem pendant) texture(pendant.getPendantTexture());
        }
        var secret = AetherItems.BLUE_CAPE.toStack();
        secret.set(DataComponents.CUSTOM_NAME, Component.literal("swuff_'s cape"));
        capes.add(secret);
        var slot = AccessoriesCapability.get(mc.player).getContainer(AetherAccessorySlots.getCapeSlotType()).getAccessories();
        var saved = slot.getItem(0);
        try {
            for (var cape : capes) {
                slot.setItem(0, cape);
                var path = AetherMixinHooks.getCapeTexture(cape);
                texture(path);
                var skin = mc.player.getSkin();
                if (skin.cape() == null || skin.elytra() == null || !path.equals(skin.cape().texturePath())
                        || !path.equals(skin.elytra().texturePath())) missing.add("player cape or elytra " + path);
            }
        } finally {
            slot.setItem(0, saved);
        }
        Aether.LOGGER.info("Inspected {} item models, {} armor pieces, {} trims and {} capes", items, armor, trims, capes.size());
    }

    private static EquipmentClientInfo.LayerType layer(EquipmentSlot slot) {
        return slot == EquipmentSlot.LEGS ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID;
    }

    private void equipment(ItemStack stack) {
        var equip = stack.get(DataComponents.EQUIPPABLE);
        var id = equip.assetId().orElseThrow().identifier();
        var file = FileToIdConverter.json("equipment").idToFile(id);
        try (var reader = mc.getResourceManager().openAsReader(file)) {
            var info = EquipmentClientInfo.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
            var type = layer(equip.slot());
            if (info.getLayers(type).isEmpty()) missing.add("equipment " + id + " " + type);
            for (var skin : info.getLayers(type)) texture(skin.getTextureLocation(type));
        } catch (IOException e) {
            throw new AssertionError("Missing equipment file " + file, e);
        }
    }

    private void alternateModels() {
        var hammer = AetherItems.HAMMER_OF_KINGBDOGZ.toStack();
        var candy = AetherItems.CANDY_CANE_SWORD.toStack();
        hammer.set(DataComponents.CUSTOM_NAME, Component.literal("HAMMER OF JEB"));
        candy.set(DataComponents.CUSTOM_NAME, Component.literal("green candy cane sword"));
        expectSprite(hammer, mc.player, "hammer_of_jeb");
        expectSprite(candy, mc.player, "green_candy_cane_sword");
        var bow = AetherItems.PHOENIX_BOW.toStack();
        var archer = new Zombie(mc.level) {
            int ticks;
            @Override public boolean isUsingItem() { return true; }
            @Override public ItemStack getUseItem() { return bow; }
            @Override public int getUseItemRemainingTicks() { return bow.getUseDuration(this) - ticks; }
        };
        for (int stage = 0; stage < 3; stage++) {
            archer.ticks = switch (stage) { case 0 -> 1; case 1 -> 13; default -> 18; };
            expectSprite(bow, archer, "phoenix_bow_pulling_" + stage);
        }
    }

    private void expectSprite(ItemStack stack, LivingEntity owner, String name) {
        var expected = Identifier.fromNamespaceAndPath(Aether.MODID, "item/weapons/" + name);
        if (!itemSprites(stack, owner).contains(expected)) missing.add("alternate model " + expected);
    }

    private void gui() {
        var gui = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        var converter = new FileToIdConverter("textures/gui/sprites", ".png");
        var sprites = converter.listMatchingResourcesFromNamespace(mc.getResourceManager(), Aether.MODID);
        for (var path : sprites.keySet()) sprite(gui.getSprite(converter.fileToId(path)), path);
        var blocks = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        for (var marker : List.of("lock", "exclamation", "door", "treasure")) {
            var id = Identifier.fromNamespaceAndPath(Aether.MODID, "block/dungeon/" + marker);
            sprite(blocks.getSprite(id), id);
        }
        for (var chest : List.of(AetherAtlases.TREASURE_CHEST_MATERIAL, AetherAtlases.TREASURE_CHEST_LEFT_MATERIAL,
                AetherAtlases.TREASURE_CHEST_RIGHT_MATERIAL)) sprite(mc.getAtlasManager().get(chest), chest);
        Aether.LOGGER.info("Inspected {} GUI sprites and treasure chest materials", sprites.size());
    }

    private void moa() {
        var gui = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        for (var skin : MoaSkins.getMoaSkins().values()) {
            sprite(gui.getSprite(skin.getIconLocation()), skin.getIconLocation());
            texture(skin.getSkinLocation());
            texture(skin.getSaddleLocation());
            if (skin.getEmissiveLocation() != null) texture(skin.getEmissiveLocation());
            if (skin.getHatLocation() != null) texture(skin.getHatLocation());
            if (skin.getHatEmissiveLocation() != null) texture(skin.getHatEmissiveLocation());
            if (skin.getSaddleEmissiveLocation() != null) texture(skin.getSaddleEmissiveLocation());
        }
        var moa = new Moa(AetherEntityTypes.MOA.get(), mc.level);
        var renderer = mc.getEntityRenderDispatcher().getRenderer(moa);
        moa.setSaddled(true);
        for (var type : List.of(AetherMoaTypes.BLUE, AetherMoaTypes.BLACK, AetherMoaTypes.WHITE)) {
            moa.setMoaTypeByKey(type);
            var state = (MoaRenderState) renderer.createRenderState(moa, 1.0F);
            if (!state.saddle) missing.add("saddle for " + type);
            texture(state.location);
            texture(state.saddleLocation);
        }
        Aether.LOGGER.info("Inspected {} Moa skins and three saddle variants", MoaSkins.getMoaSkins().size());
    }
}
