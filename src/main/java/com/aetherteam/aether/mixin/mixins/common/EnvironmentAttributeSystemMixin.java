package com.aetherteam.aether.mixin.mixins.common;

import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnvironmentAttributeSystem.class)
public class EnvironmentAttributeSystemMixin {
    // Reuse vanilla day and moon tracks while sampling them from the independent Aether clock.
    @ModifyExpressionValue(method = "addDefaultLayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;clockManager()Lnet/minecraft/world/clock/ClockManager;"), require = 1)
    private static ClockManager aether$timelineClock(ClockManager manager, EnvironmentAttributeSystem.Builder builder, Level level) {
        if (!level.dimension().equals(AetherDimensions.AETHER_LEVEL)) {
            return manager;
        }
        var aetherClock = level.registryAccess().getOrThrow(AetherDimensions.AETHER_CLOCK);
        return clock -> manager.getTotalTicks(clock.is(WorldClocks.OVERWORLD) ? aetherClock : clock);
    }
}
