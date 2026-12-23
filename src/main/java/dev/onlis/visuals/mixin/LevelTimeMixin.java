package dev.onlis.visuals.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static dev.onlis.visuals.Feature.TIME_CHANGER;

@Mixin(Level.class)
abstract class LevelTimeMixin {
    @Inject(method="getDayTime", at=@At("RETURN"),cancellable=true)
    private void onlis$skyClock(CallbackInfoReturnable<Long> result) {
        if ((Object)this instanceof ClientLevel && TIME_CHANGER.enabled) {
            int time=switch (TIME_CHANGER.mode("mode")) {
                case 1 -> 12500; case 2 -> 18000; case 3 -> 23000; default -> 6000;
            };
            long day=Math.floorDiv(result.getReturnValueJ(),24000L);
            result.setReturnValue(day*24000L+Math.floorMod(time+(int)TIME_CHANGER.val("offset"),24000));
        }
    }
}
