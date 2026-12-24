package com.aetherteam.aether;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

final class AetherPacks {
    private AetherPacks() {}

    static void register(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES) {
            add(event, "classic_125", "125", false);
            add(event, "classic_b173", "b173", false);
            add(event, "colorblind", "colorblind", false);
            add(event, "tooltips", "tooltips", false);
            if (ModList.get().isLoaded("ctm")) add(event, "ctm_fix", "ctm", true);
            if (ModList.get().isLoaded("tipsmod") && AetherConfig.STARTUP.enable_trivia.get()) add(event, "tips", "tips", false);
        } else {
            add(event, "temporary_freezing", "freezing", AetherConfig.COMMON.add_temporary_freezing_automatically.get());
            add(event, "ruined_portal", "ruined_portal", AetherConfig.COMMON.add_ruined_portal_automatically.get());
            if (ModList.get().isLoaded("immersive_portals_core") && AetherConfig.COMMON.enable_immersive_portals_compatibility.get()) {
                add(event, "imm_ptl_compat", "imm_ptl_compat", true);
            }
        }
    }

    private static void add(AddPackFindersEvent event, String path, String key, boolean autoEnable) {
        event.addPackFinders(Identifier.fromNamespaceAndPath(Aether.MODID, "packs/" + path), event.getPackType(),
                Component.translatable("pack.aether." + key + ".title"),
                PackSource.create(PackSource.BUILT_IN::decorate, autoEnable), false, Pack.Position.TOP);
    }
}
