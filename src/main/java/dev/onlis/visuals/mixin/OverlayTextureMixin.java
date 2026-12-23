package dev.onlis.visuals.mixin;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.onlis.visuals.Feature;
import dev.onlis.visuals.Hands;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
    @Shadow @Final private DynamicTexture texture;

    @Inject(method = "getTextureView", at = @At("HEAD"), cancellable = true)
    private void onlis$tint(CallbackInfoReturnable<GpuTextureView> cir) {
        if (Feature.HIT_COLOR.enabled) cir.setReturnValue(Hands.damageOverlay(texture));
    }
}
