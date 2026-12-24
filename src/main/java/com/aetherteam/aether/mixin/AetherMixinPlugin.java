package com.aetherteam.aether.mixin;

import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class AetherMixinPlugin implements IMixinConfigPlugin {
    private boolean isOptiFineInstalled = false;
    private boolean isTwilightForestInstalled = false;

    @Override
    public void onLoad(String mixinPackage) {
        try {
            Class.forName("optifine.Installer", false, getClass().getClassLoader());
            isOptiFineInstalled = true;
        } catch (ClassNotFoundException ignored) {
        }
        this.isTwilightForestInstalled = FMLLoader.getCurrent().getLoadingModList().getModFileById("twilightforest") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith("com.aetherteam.aether.mixin.mixins.common.compat.twilight.") && !this.isTwilightForestInstalled) {
            return false;
        }

        if (this.isOptiFineInstalled) {
            if (mixinClassName.equals("com.aetherteam.aether.mixin.mixins.client.BossHealthOverlayMixin")) return false;
            if (mixinClassName.equals("com.aetherteam.aether.mixin.mixins.client.optifine.BossHealthOverlayMixin")) return true;
        }

        return !mixinClassName.equals("com.aetherteam.aether.mixin.mixins.client.optifine.BossHealthOverlayMixin");
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
