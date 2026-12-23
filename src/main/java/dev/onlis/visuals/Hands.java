package dev.onlis.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.listener.Priority;

import static dev.onlis.visuals.Feature.*;

/** All state is client render state. No player equipment, swing timers or game options are changed. */
public final class Hands {
    private static final ClientAsset.ResourceTexture CAPE_TEXTURE =
        new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("onlisvisuals", "entity/cape"));
    private static final Motion main = new Motion(), off = new Motion();
    private static HandPass pass;
    private static float handFov;
    private static int capeColor, hitColor;
    private static DynamicTexture cape, hit;
    private static PlayerSkin sourceSkin, capeSkin;

    private Hands() {}

    public static void init() {
        RenderHandEvent.BUS.addListener(event -> event.getHand() == InteractionHand.OFF_HAND
                && OFFHAND.enabled && OFFHAND.flag("hide"));
        // Minecraft computes the item projection separately from the world projection.
        // This is used only to scissor the filter. The shaders use the actual projection UBO.
        ViewportEvent.ComputeFov.BUS.addListener(Priority.MONITOR, event -> {
            if (!event.usedConfiguredFov()) handFov = event.getFOV();
        });
    }

    private static int side(AbstractClientPlayer player, InteractionHand hand) {
        return (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND) ? 1 : -1;
    }

    /** Called inside vanilla's push/pop pair for exactly one arm. */
    public static void pose(AbstractClientPlayer player, float partialTick, InteractionHand hand,
                            float swing, ItemStack stack, PoseStack poses) {
        boolean secondary = hand == InteractionHand.OFF_HAND;
        int dir = side(player, hand);
        if (VIEW_MODEL.enabled) position(poses, VIEW_MODEL, dir);
        if (secondary && OFFHAND.enabled) position(poses, OFFHAND, dir);
        if (HAND_DYNAMICS.enabled) {
            (secondary ? off : main).apply(poses, player, partialTick, dir);
        }
        if (SWORD_ANIMATIONS.enabled && swing > 0 && stack.is(ItemTags.SWORDS)) {
            animate(poses, dir, swing);
        }
    }

    private static void position(PoseStack poses, Feature feature, int dir) {
        float s = feature.val("scale") * .01f;
        float depth = feature == VIEW_MODEL ? .003f * feature.val("z") : 0;
        // Scale about the hand. A uniform scale about the camera leaves screen size unchanged.
        poses.translate(dir * (.004f * feature.val("x") + .5f * (1 - s)),
                .004f * feature.val("y") - .42f * (1 - s), depth - .72f * (1 - s));
        poses.scale(s, s, s);
    }

    private static void animate(PoseStack poses, int dir, float swing) {
        float phase = Mth.PI * swing;
        float gain = SWORD_ANIMATIONS.val("strength") * .01f;
        float stroke = Mth.sin(phase) * gain;
        float arc = Mth.sin(phase * 2) * gain;
        poses.translate(dir * .36f, -.34f, -.69f);
        switch (SWORD_ANIMATIONS.mode("mode")) {
            case 0 -> {
                poses.mulPose(Axis.ZP.rotationDegrees(dir * (35 * stroke + 18 * arc)));
                poses.mulPose(Axis.XP.rotationDegrees(-24 * stroke));
                poses.mulPose(Axis.YP.rotationDegrees(dir * 18 * arc));
            }
            case 1 -> {
                poses.translate(-dir * .16f * stroke, .075f * arc, -.06f * stroke);
                poses.mulPose(Axis.YP.rotationDegrees(-dir * 55 * stroke));
                poses.mulPose(Axis.ZP.rotationDegrees(dir * (56 * stroke - 18 * arc)));
            }
            case 2 -> {
                poses.translate(-dir * .16f * stroke, .085f * stroke, -.46f * stroke * stroke);
                poses.mulPose(Axis.XP.rotationDegrees(-58 * stroke));
                poses.mulPose(Axis.YP.rotationDegrees(-dir * 20 * stroke));
            }
        }
        poses.translate(-dir * .36f, .34f, .69f);
    }

    /** Read the exact, already transformed quads that vanilla is about to draw. */
    public static void sword(AbstractClientPlayer player, float partialTick, InteractionHand hand,
                             float swing, ItemStack stack, SubmitNodeCollector nodes) {
        if (!CUSTOM_HAND.enabled && !SWORD_TRAIL.enabled) {
            if (pass != null) pass.clearTrail(hand);
            return;
        }
        if (!stack.is(ItemTags.SWORDS) || !(nodes instanceof SubmitNodeStorage storage)) {
            if (pass != null) pass.clearTrail(hand);
            return;
        }
        if (pass == null) pass = new HandPass();
        pass.render(storage.order(0).getItemSubmits(), hand, side(player, hand) < 0, handFov,
                player.getId(), (player.tickCount + (double)partialTick) * .05, swing);
    }

    private static boolean local(AvatarRenderState state) {
        var player = Minecraft.getInstance().player;
        return player != null && state.id == player.getId();
    }

    public static int armorColor(Object state, int original) {
        if (!ARMOR_COLOR.enabled || !(state instanceof HumanoidRenderState)) return original;
        if (ARMOR_COLOR.flag("self") && !(state instanceof AvatarRenderState avatar && local(avatar))) {
            return original;
        }
        return ARGB.srgbLerp(ARMOR_COLOR.val("strength") * .01f, original, ARMOR_COLOR.color("color"));
    }

    /** Only the cape layer sees this texture. The real skin and elytra are untouched. */
    public static boolean customCape(AvatarRenderState state) {
        return CAPE.enabled && local(state);
    }

    public static PlayerSkin capeSkin(AvatarRenderState state) {
        if (!customCape(state)) return state.skin;
        int color = CAPE.color("color");
        if (cape == null) {
            cape = new DynamicTexture("OnlisVisuals cape", 64, 32, false);
            Minecraft.getInstance().getTextureManager().register(CAPE_TEXTURE.texturePath(), cape);
        }
        if (color != capeColor) {
            NativeImage pixels = cape.getPixels();
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 64; x++) {
                    float light = .98f - .34f * Math.min(y, 17) / 17f - .025f * ((x + y) & 1);
                    pixels.setPixel(x, y, ARGB.scaleRGB(color, light));
                }
            }
            cape.upload();
            capeColor = color;
        }
        PlayerSkin skin = state.skin;
        if (skin != sourceSkin) {
            sourceSkin = skin;
            capeSkin = new PlayerSkin(skin.body(), CAPE_TEXTURE, skin.elytra(), skin.model(), skin.secure());
        }
        return capeSkin;
    }

    /** Duplicate the tiny overlay atlas so toggling off immediately restores the real one. */
    public static GpuTextureView damageOverlay(DynamicTexture vanilla) {
        int color = ARGB.color(1f - HIT_COLOR.val("strength") * .01f, HIT_COLOR.color("color"));
        if (hit == null || color != hitColor) {
            NativeImage source = vanilla.getPixels();
            if (source == null) return vanilla.getTextureView();
            if (hit == null) hit = new DynamicTexture("OnlisVisuals hurt tint", source.getWidth(), source.getHeight(), false);
            NativeImage pixels = hit.getPixels();
            pixels.copyFrom(source);
            // The entity shader mixes overlay RGB toward texture RGB by overlay alpha.
            for (int x = 0; x < pixels.getWidth(); x++) pixels.setPixel(x, OverlayTexture.RED_OVERLAY_V, color);
            hit.upload();
            hitColor = color;
        }
        return hit.getTextureView();
    }

    public static void close() {
        if (pass != null) pass.close();
        pass = null;
        if (hit != null) hit.close();
        hit = null;
        // TextureManager owns the registered cape and releases it on shutdown.
        cape = null;
        sourceSkin = capeSkin = null;
        hitColor = capeColor = 0;
    }

    private static final class Motion {
        private int id;
        private double time = -1;
        private float yaw, pitch;

        void apply(PoseStack poses, AbstractClientPlayer player, float partialTick, int dir) {
            double now = (player.tickCount + (double)partialTick) * .05;
            double dt = now - time;
            time = now;
            float y = player.getViewYRot(partialTick), x = player.getViewXRot(partialTick);
            if (dt < 0 || dt > .3 || id != player.getId()) {
                yaw = y;
                pitch = x;
                id = player.getId();
            }
            float blend = (float)-Math.expm1(-14 * Math.max(0, dt));
            yaw += Mth.wrapDegrees(y - yaw) * blend;
            pitch += (x - pitch) * blend;
            float gain = HAND_DYNAMICS.val("strength") * .01f;
            float horizontal = Math.clamp(Mth.wrapDegrees(yaw - y), -24, 24) * gain;
            float vertical = Math.clamp(pitch - x, -18, 18) * gain;
            float sway = HAND_DYNAMICS.flag("sway") ? (float)Math.sin(now * 2.8) * gain : 0;
            poses.translate(.003f * horizontal + .009f * dir * sway, -.003f * vertical + .012f * sway, 0);
            poses.mulPose(Axis.ZP.rotationDegrees(.3f * horizontal + dir * 1.3f * sway));
            poses.mulPose(Axis.XP.rotationDegrees(.35f * vertical));
        }
    }
}
