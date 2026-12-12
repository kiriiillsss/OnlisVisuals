package dev.lumen.mixin;

import dev.lumen.Editor;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
abstract class KeyboardMixin {
    @Inject(method="method_1466", at=@At("HEAD"), cancellable=true, remap=false)
    private void lumen$key(long window, int action, KeyInput key, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (action == 1 && key.key() == 344 && mc.player != null && mc.getOverlay() == null) {
            if (mc.currentScreen instanceof Editor menu) menu.close();
            else if (mc.currentScreen == null) mc.setScreen(new Editor());
            else return;
            ci.cancel();
        }
    }
}
