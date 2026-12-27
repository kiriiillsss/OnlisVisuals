package io.github.kiriiillsss.skyhook.mixin;

import io.github.kiriiillsss.skyhook.LocalHook;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FishingRodItem.class, remap = false)
abstract class FishingRodMixin {
    // Vanilla calls FishingHook.retrieve only on the logical server. Observe
    // use here and let the normal cast/reel action continue unmodified.
    @Inject(method = "use", at = @At("HEAD"))
    private void skyhook$use(Level level, Player player, InteractionHand hand,
                             CallbackInfoReturnable<InteractionResult> ci) {
        if (level.isClientSide() && player.isLocalPlayer() && player.fishing instanceof LocalHook hook) {
            hook.skyhook$reel(player);
        }
    }
}
