package dev.lumen.mixin;
import dev.lumen.Hud;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
abstract class MouseMixin {
    @Inject(method="method_1601", at=@At("HEAD"), remap=false)
    private void lumen$click(long window, MouseInput input, int action, CallbackInfo ci) {
        if (action == 1 && input.button() == 0) Hud.click();
    }
}
