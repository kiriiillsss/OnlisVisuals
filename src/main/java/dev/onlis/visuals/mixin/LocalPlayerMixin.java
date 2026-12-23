package dev.onlis.visuals.mixin;

import dev.onlis.visuals.OnlisVisuals;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method="drop",at=@At("HEAD"),cancellable=true)
    private void onlis$drop(CallbackInfoReturnable<Boolean> result) {
        if (OnlisVisuals.guard()) result.setReturnValue(false);
    }
}
