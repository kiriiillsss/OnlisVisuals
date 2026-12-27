package io.github.kiriiillsss.skyhook.mixin;

import io.github.kiriiillsss.skyhook.Launch;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FishingHook.class, remap = false)
abstract class FishingHookMixin {
    // Relative coordinates keep sub-block precision even at the world border.
    @Unique private static final EntityDataAccessor<Optional<BlockPos>> SKYHOOK_BLOCK =
            SynchedEntityData.defineId(FishingHook.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    @Unique private static final EntityDataAccessor<Vector3fc> SKYHOOK_OFFSET =
            SynchedEntityData.defineId(FishingHook.class, EntityDataSerializers.VECTOR3);
    @Unique private BlockState skyhook$support;

    @Shadow private boolean shouldStopFishing(Player player) { throw new AssertionError(); }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void skyhook$define(SynchedEntityData.Builder data, CallbackInfo ci) {
        data.define(SKYHOOK_BLOCK, Optional.empty());
        data.define(SKYHOOK_OFFSET, new Vector3f());
    }

    @Inject(method = "onHitBlock", at = @At("TAIL"))
    private void skyhook$attach(BlockHitResult hit, CallbackInfo ci) {
        FishingHook hook = (FishingHook) (Object) this;
        if (!(hook.level() instanceof ServerLevel level) || hit.isInside() || hit.isWorldBorderHit()
                || hit.getDirection() == Direction.UP || hook.getHookedIn() != null
                || hook.getPlayerOwner() == null || hook.isRemoved()) return;

        BlockPos block = hit.getBlockPos().immutable();
        BlockState state = level.getBlockState(block);
        if (state.getCollisionShape(level, block).isEmpty()) return;
        Vec3 point = hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.14));
        Vec3 local = point.subtract(Vec3.atLowerCornerOf(block));
        skyhook$support = state;
        hook.getEntityData().set(SKYHOOK_OFFSET, new Vector3f((float)local.x, (float)local.y, (float)local.z));
        hook.getEntityData().set(SKYHOOK_BLOCK, Optional.of(block));
        level.playSound(null, point.x, point.y, point.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0F, 1.25F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 7, .07, .07, .07, .06);
    }

    // Keep vanilla's ownership, range and equipment checks. Also stop movement
    // on the impact tick itself, before gravity can slide the bobber down.
    @Inject(method = "tick", cancellable = true, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/FishingHook;onGround()Z", ordinal = 0),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/FishingHook;checkCollision()V", shift = At.Shift.AFTER)
    }, require = 2)
    private void skyhook$hold(CallbackInfo ci) {
        FishingHook hook = (FishingHook) (Object) this;
        BlockPos block = hook.getEntityData().get(SKYHOOK_BLOCK).orElse(null);
        if (block == null) return;
        ci.cancel();
        if (!hook.level().isClientSide() && hook.level().getBlockState(block) != skyhook$support) {
            hook.discard();
            return;
        }
        hook.getInterpolation().cancel();
        Vector3fc offset = hook.getEntityData().get(SKYHOOK_OFFSET);
        hook.setPos(block.getX() + (double)offset.x(), block.getY() + (double)offset.y(),
                block.getZ() + (double)offset.z());
        hook.setDeltaMovement(Vec3.ZERO);
    }

    @Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
    private void skyhook$reel(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        FishingHook hook = (FishingHook) (Object) this;
        if (!(hook.level() instanceof ServerLevel level)) return;
        BlockPos block = hook.getEntityData().get(SKYHOOK_BLOCK).orElse(null);
        if (block == null) return;
        Player owner = hook.getPlayerOwner();
        cir.setReturnValue(0);
        if (hook.isRemoved()) return;
        if (owner == null || owner.fishing != hook || owner.level() != level || owner.isPassenger()
                || !owner.isAlive() || shouldStopFishing(owner) || level.getBlockState(block) != skyhook$support) {
            hook.discard();
            return;
        }

        Vec3 delta = hook.position().subtract(owner.position());
        Launch launch = Launch.toward(delta.x, delta.y, delta.z, owner.onGround());
        owner.setDeltaMovement(launch.x(), launch.y(), launch.z());
        owner.hurtMarked = true;
        // Use the vanilla wind-charge mechanic. Landing below the launch point
        // still counts the extra distance fallen.
        owner.currentImpulseImpactPos = owner.position();
        owner.setIgnoreFallDamageFromCurrentImpulse(true);
        owner.fallDistance = 0;
        level.sendParticles(ParticleTypes.SMALL_GUST, owner.getX(), owner.getY() + .2, owner.getZ(),
                5, .2, .08, .2, .04);
        hook.discard();
        cir.setReturnValue(1);
    }
}
