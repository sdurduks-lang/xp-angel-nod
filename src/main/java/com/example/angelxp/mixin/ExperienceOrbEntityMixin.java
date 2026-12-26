package com.example.angelxp.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceOrbEntity.class)
public abstract class ExperienceOrbEntityMixin extends Entity {

    @Shadow private int amount;
    @Shadow private PlayerEntity target;

    @Unique private int angelxp$animTicks = 0;
    @Unique private double angelxp$angleOffset = 0;
    @Unique private boolean angelxp$isAnimating = false;

    public ExperienceOrbEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void angelxp$customTick(CallbackInfo ci) {
        if (this.getWorld().isClient()) return;

        PlayerEntity closestPlayer = this.getWorld().getClosestPlayer(this, 6.0);
        if (closestPlayer == null || closestPlayer.isSpectator()) {
            this.angelxp$isAnimating = false;
            this.angelxp$animTicks = 0;
            return;
        }

        double distSq = this.squaredDistanceTo(closestPlayer);
        if (!this.angelxp$isAnimating && distSq < 25.0) {
            this.angelxp$isAnimating = true;
            this.angelxp$animTicks = 0;
            this.angelxp$angleOffset = this.random.nextDouble() * Math.PI * 2;
            this.setNoGravity(true);
        }

        if (this.angelxp$isAnimating && this.getWorld() instanceof ServerWorld serverWorld) {
            this.angelxp$animTicks++;
            Vec3d playerCenter = closestPlayer.getPos().add(0, closestPlayer.getHeight() * 0.65, 0);

            // Фаза 1: кружение по спирали вокруг игрока (1.5 секунды)
            if (this.angelxp$animTicks <= 30) {
                double progress = this.angelxp$animTicks / 30.0;
                double radius = 1.8 - (progress * 0.7);
                double angle = this.angelxp$angleOffset + (this.angelxp$animTicks * 0.35);
                double heightOffset = Math.sin(progress * Math.PI) * 0.9 + 0.3;

                double targetX = playerCenter.x + Math.cos(angle) * radius;
                double targetY = playerCenter.y + heightOffset;
                double targetZ = playerCenter.z + Math.sin(angle) * radius;

                Vec3d newPos = this.getPos().lerp(new Vec3d(targetX, targetY, targetZ), 0.35);
                this.setPosition(newPos);
                this.setVelocity(Vec3d.ZERO);

                serverWorld.spawnParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 1, 0.02, 0.02, 0.02, 0.01);
                if (this.angelxp$animTicks % 2 == 0) {
                    serverWorld.spawnParticles(ParticleTypes.GLOW, this.getX(), this.getY(), this.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
                }

                ci.cancel();
                return;
            }

            // Фаза 2: ангельское вхождение в игрока
            if (this.angelxp$animTicks <= 45) {
                double absorbProgress = (this.angelxp$animTicks - 30) / 15.0;
                Vec3d newPos = this.getPos().lerp(playerCenter, 0.25 + absorbProgress * 0.65);
                this.setPosition(newPos);

                serverWorld.spawnParticles(ParticleTypes.ENCHANT, this.getX(), this.getY(), this.getZ(), 2, 0.05, 0.05, 0.05, 0.05);
                serverWorld.spawnParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.02);

                if (this.squaredDistanceTo(playerCenter) < 0.35 || this.angelxp$animTicks == 45) {
                    closestPlayer.addExperience(this.amount);
                    serverWorld.spawnParticles(ParticleTypes.FLASH, playerCenter.x, playerCenter.y, playerCenter.z, 1, 0, 0, 0, 0);
                    serverWorld.spawnParticles(ParticleTypes.END_ROD, playerCenter.x, playerCenter.y, playerCenter.z, 10, 0.3, 0.4, 0.3, 0.08);
                    serverWorld.playSound(null, playerCenter.x, playerCenter.y, playerCenter.z,
                            SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.3f + this.random.nextFloat() * 0.4f);
                    this.discard();
                }

                ci.cancel();
            }
        }
    }

    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    private void angelxp$preventEarlyPickup(PlayerEntity player, CallbackInfo ci) {
        if (this.angelxp$isAnimating && this.angelxp$animTicks < 35) {
            ci.cancel();
        }
    }
}
