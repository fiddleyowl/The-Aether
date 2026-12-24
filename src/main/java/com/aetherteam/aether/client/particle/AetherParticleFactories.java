package com.aetherteam.aether.client.particle;

import net.minecraft.client.particle.SnowflakeParticle;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class AetherParticleFactories {
    private AetherParticleFactories() {}

    public static void registerParticleFactories(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AetherParticleTypes.AETHER_PORTAL.get(), AetherPortalParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.CRYSTAL_LEAVES.get(), CrystalLeavesParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.BOSS_DOORWAY_BLOCK.get(), DungeonBlockOverlayParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.EVIL_WHIRLWIND.get(), EvilWhirlwindParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.FROZEN.get(), FrozenParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.GOLDEN_OAK_LEAVES.get(), GoldenOakLeavesParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.HOLIDAY_LEAVES.get(), HolidayLeavesParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.PASSIVE_WHIRLWIND.get(), PassiveWhirlwindParticle.Factory::new);
        event.registerSpriteSet(AetherParticleTypes.ZEPHYR_SNOWFLAKE.get(), SnowflakeParticle.Provider::new);
    }
}
