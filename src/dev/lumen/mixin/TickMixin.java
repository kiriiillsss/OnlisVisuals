package dev.lumen.mixin;
import dev.lumen.Hud;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
abstract class TickMixin {
    @Inject(method="method_1574", at=@At("TAIL"), remap=false)
    private void lumen$tick(CallbackInfo ci) { Hud.tick(); }
}
