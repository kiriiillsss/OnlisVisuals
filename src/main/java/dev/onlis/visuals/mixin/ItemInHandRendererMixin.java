package dev.onlis.visuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.onlis.visuals.Hands;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
    private void onlis$pose(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                            float swing, ItemStack stack, float equip, PoseStack poses,
                            SubmitNodeCollector collector, int light, CallbackInfo ci) {
        Hands.pose(player, partialTick, hand, swing, stack, poses);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void onlis$sword(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                             float swing, ItemStack stack, float equip, PoseStack poses,
                             SubmitNodeCollector collector, int light, CallbackInfo ci) {
        Hands.sword(player, partialTick, hand, swing, stack, collector);
    }
}
