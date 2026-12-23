package dev.onlis.visuals.mixin;

import dev.onlis.visuals.Effects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class PacketMixin {
    @Inject(method="handleEntityEvent",at=@At("TAIL"))
    private void onlis$totem(ClientboundEntityEventPacket packet,CallbackInfo ci) {
        var level=Minecraft.getInstance().level;
        if (level!=null && packet.getEventId()==35 && packet.getEntity(level) instanceof LivingEntity entity)
            Effects.totem(entity);
    }
    @Inject(method="handleDamageEvent",at=@At("TAIL"))
    private void onlis$damage(ClientboundDamageEventPacket packet,CallbackInfo ci) { Effects.damage(packet); }
}
