package dev.lumen.mixin;

import dev.lumen.Hud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class HudMixin {
    @Inject(method="method_1753", at=@At("TAIL"), remap=false)
    private void lumen$render(DrawContext context, RenderTickCounter ticks, CallbackInfo ci) {
        Hud.render(context);
    }

    @Inject(method="method_1736", at=@At("HEAD"), cancellable=true, remap=false)
    private void lumen$crosshair(DrawContext context, RenderTickCounter ticks, CallbackInfo ci) {
        if (Hud.crosshair(context)) ci.cancel();
    }
}
