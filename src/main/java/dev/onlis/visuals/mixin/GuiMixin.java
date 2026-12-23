package dev.onlis.visuals.mixin;

import dev.onlis.visuals.Hud;
import dev.onlis.visuals.OnlisVisuals;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static dev.onlis.visuals.Feature.*;

@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void onlis$menu(CallbackInfo ci) {
        if (OnlisVisuals.menu()) ci.cancel();
    }
    @Inject(method="renderCrosshair",at=@At("HEAD"),cancellable=true)
    private void onlis$crosshair(CallbackInfo ci) {
        if (CROSSHAIR.enabled && OnlisVisuals.active()) ci.cancel();
    }
    @Inject(method="renderVignette",at=@At("HEAD"),cancellable=true)
    private void onlis$vignette(CallbackInfo ci) {
        if (RENDER_TWEAKS.enabled && RENDER_TWEAKS.flag("vignette")) ci.cancel();
    }
    @Inject(method="renderEffects",at=@At("HEAD"),cancellable=true)
    private void onlis$effects(CallbackInfo ci) {
        if (POTIONS.enabled && OnlisVisuals.active()) ci.cancel();
    }
    @Inject(method="renderItemHotbar",at=@At("HEAD"),cancellable=true)
    private void onlis$hotbar(GuiGraphics graphics,DeltaTracker tracker,CallbackInfo ci) {
        if (HOTBAR.enabled && OnlisVisuals.active() && Hud.hotbar(graphics)) ci.cancel();
    }
}
