package io.github.kiriiillsss.skyhook.mixin;

import io.github.kiriiillsss.skyhook.Launch;
import io.github.kiriiillsss.skyhook.LocalHook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FishingHook.class, remap = false)
abstract class FishingHookMixin implements LocalHook {
    // Local fields only. Never change vanilla entity metadata or packet formats.
    @Unique private Vec3 skyhook$anchor;
    @Unique private BlockPos skyhook$block;
    @Unique private BlockState skyhook$support;
    @Unique private boolean skyhook$finished;

    @Unique
    private boolean skyhook$canUse(FishingHook hook, Player owner) {
        return owner != null && owner.isLocalPlayer() && owner.fishing == hook
                && owner.level() == hook.level() && hook.level().isClientSide()
                && owner.isAlive() && !owner.isSpectator() && !owner.isPassenger()
                && !hook.isRemoved() && hook.getHookedIn() == null
                && owner.isHolding(Items.FISHING_ROD);
    }

    @Unique
    private boolean skyhook$valid(FishingHook hook, Player owner) {
        return skyhook$anchor != null && skyhook$canUse(hook, owner)
                && owner.position().distanceToSqr(skyhook$anchor) <= 1024.0
                && hook.level().getBlockState(skyhook$block) == skyhook$support;
    }

    @Inject(method = "onHitBlock", at = @At("TAIL"))
    private void skyhook$attach(BlockHitResult hit, CallbackInfo ci) {
        FishingHook hook = (FishingHook) (Object) this;
        Level level = hook.level();
        if (skyhook$finished || skyhook$anchor != null || !level.isClientSide()
                || hit.isInside() || hit.isWorldBorderHit() || hit.getDirection() == Direction.UP
                || !skyhook$canUse(hook, hook.getPlayerOwner())) return;
        BlockPos block = hit.getBlockPos().immutable();
        BlockState state = level.getBlockState(block);
        if (state.getCollisionShape(level, block).isEmpty()) return;
        Vec3 point = hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.14));
        skyhook$block = block;
        skyhook$support = state;
        skyhook$anchor = point;
        level.playLocalSound(point.x, point.y, point.z, SoundEvents.CHAIN_HIT,
                SoundSource.PLAYERS, 1.0F, 1.25F, false);
        for (int i = 0; i < 7; ++i) {
            double angle = i * Math.PI * 2 / 7;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z,
                    .09 * Math.cos(angle), .03 + .03 * (i % 3), .09 * Math.sin(angle));
        }
    }

    // Stop local falling on the impact tick and on subsequent ticks. Leave
    // normal entity updates and removal to Minecraft and its server.
    @Inject(method = "tick", cancellable = true, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/FishingHook;onGround()Z", ordinal = 0),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/FishingHook;checkCollision()V", shift = At.Shift.AFTER)
    }, require = 2)
    private void skyhook$hold(CallbackInfo ci) {
        if (skyhook$anchor == null) return;
        FishingHook hook = (FishingHook) (Object) this;
        if (!skyhook$valid(hook, hook.getPlayerOwner())) {
            skyhook$anchor = null;
            skyhook$finished = true;
            return;
        }
        hook.getInterpolation().cancel();
        hook.setPos(skyhook$anchor.x, skyhook$anchor.y, skyhook$anchor.z);
        hook.setDeltaMovement(Vec3.ZERO);
        ci.cancel();
    }

    @Override
    public void skyhook$reel(Player player) {
        FishingHook hook = (FishingHook) (Object) this;
        if (skyhook$finished || player != hook.getPlayerOwner()) return;
        // A delayed server removal must never allow two launches from one cast.
        skyhook$finished = true;
        boolean launch = skyhook$valid(hook, player);
        Vec3 point = skyhook$anchor;
        skyhook$anchor = null;
        if (!launch) return;

        Vec3 delta = point.subtract(player.position());
        Launch velocity = Launch.toward(delta.x, delta.y, delta.z, player.onGround());
        player.setDeltaMovement(velocity.x(), velocity.y(), velocity.z());
        player.level().addParticle(ParticleTypes.SMALL_GUST, player.getX(), player.getY() + .2,
                player.getZ(), 0, .05, 0);
    }
}
