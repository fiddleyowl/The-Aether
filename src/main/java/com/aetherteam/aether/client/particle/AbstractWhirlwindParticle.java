package com.aetherteam.aether.client.particle;

import com.aetherteam.aether.entity.monster.AbstractWhirlwind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.Comparator;

public abstract class AbstractWhirlwindParticle<T extends AbstractWhirlwind> extends SingleQuadParticle {
    private final SpriteSet animatedSprite;
    @Nullable
    protected final T whirlwind;

    public AbstractWhirlwindParticle(ClientLevel level, double xCoord, double yCoord, double zCoord, double xSpeed, double ySpeed, double zSpeed, SpriteSet sprite) {
        super(level, xCoord, yCoord, zCoord, xSpeed, ySpeed, zSpeed, sprite.get(level.getRandom()));
        this.animatedSprite = sprite;
        AABB bounds = new AABB(xCoord - 0.5, yCoord - 0.5, zCoord - 0.5, xCoord + 0.5, yCoord + 0.5, zCoord + 0.5);
        this.whirlwind = level.getEntitiesOfClass(this.getWhirlwindType(), bounds).stream()
                .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(xCoord, yCoord, zCoord)))
                .orElse(null);
        if (this.whirlwind != null) {
            this.setPos(this.whirlwind.getX(), this.whirlwind.getY(), this.whirlwind.getZ());
            this.xd = xSpeed + (this.random.nextDouble() * 2.0 - 1.0) * this.getBaseSpeedModifier();
            this.yd = ySpeed + (this.random.nextDouble() * 2.0 - 1.0) * this.getBaseSpeedModifier();
            this.zd = zSpeed + (this.random.nextDouble() * 2.0 - 1.0) * this.getBaseSpeedModifier();
        }
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        this.setSpriteFromAge(this.animatedSprite);
        if (this.whirlwind != null && this.whirlwind.isAlive()) {
            double angle = Math.atan2(this.whirlwind.getX() - this.x, this.whirlwind.getZ() - this.z) + Math.toRadians(160.0);
            double speed = Math.sqrt(this.whirlwind.distanceToSqr(this.x, this.y, this.z)) * 0.25;
            this.xd = -Math.cos(angle) * speed;
            this.zd = Math.sin(angle) * speed;
            this.yd = 0.115;
        }
        this.yd += 0.004;
        this.move(this.xd, this.yd, this.zd);
    }

    @Override
    protected Layer getLayer() {
        return Layer.OPAQUE;
    }

    protected abstract double getBaseSpeedModifier();

    public abstract Class<T> getWhirlwindType();
}
