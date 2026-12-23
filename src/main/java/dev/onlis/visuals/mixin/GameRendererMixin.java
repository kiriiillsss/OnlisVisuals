package dev.onlis.visuals.mixin;

import dev.onlis.visuals.OnlisVisuals;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method="render",at=@At("TAIL"))
    private void onlis$overlay(DeltaTracker tracker,boolean level,CallbackInfo ci) {
        if (level) OnlisVisuals.render(false);
    }
    @Inject(method="renderLevel",at=@At("RETURN"))
    private void onlis$world(CallbackInfo ci) { OnlisVisuals.render(true); }
    @Inject(method="getProjectionMatrix",at=@At("RETURN"))
    private void onlis$ratio(CallbackInfoReturnable<Matrix4f> result) { OnlisVisuals.projection(result.getReturnValue()); }
    @Inject(method="close",at=@At("HEAD"))
    private void onlis$shutdown(CallbackInfo ci) { OnlisVisuals.close(); }
}
