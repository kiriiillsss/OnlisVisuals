package dev.onlis.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import dev.onlis.visuals.Effects;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void onlis$captureWorldView(GraphicsResourceAllocator resources, DeltaTracker time,
                                       boolean outline, Camera camera, Matrix4f view, Matrix4f projection,
                                       Matrix4f cullingProjection, GpuBufferSlice fog, Vector4f fogColor,
                                       boolean sky, CallbackInfo ci) {
        Effects.capture(view, projection);
    }
}
