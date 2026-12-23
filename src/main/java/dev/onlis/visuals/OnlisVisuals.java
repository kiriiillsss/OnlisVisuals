package dev.onlis.visuals;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import static org.lwjgl.glfw.GLFW.*;
import static dev.onlis.visuals.Feature.*;

@Mod("onlisvisuals")
public final class OnlisVisuals {
    private static ClientLevel level;
    private static boolean failed;
    private static final Tween zoom = new Tween(1);
    private static double lastDrop;
    private static int lastSlot=-1;
    private static net.minecraft.world.item.Item lastItem;

    public OnlisVisuals() {
        Config.load(FMLPaths.CONFIGDIR.get().resolve("onlisvisuals.properties"));
        Hands.init();
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> tick());
        InputEvent.Key.BUS.addListener(event -> {
            Minecraft mc=Minecraft.getInstance();
            if (event.getAction()!=GLFW_PRESS || mc.screen!=null || mc.player==null || mc.getOverlay()!=null) return;
            if (event.getKey()==GLFW_KEY_RIGHT_SHIFT) ClickGui.open();
            else toggle(event.getKey());
        });
        InputEvent.MouseButton.Pre.BUS.addListener(OnlisVisuals::mouse);
        AttackEntityEvent.BUS.addListener(event -> {
            if (event.getEntity().level().isClientSide() && event.getEntity()==Minecraft.getInstance().player
                    && event.getTarget() instanceof LivingEntity living) Effects.attack(living);
            return false;
        });
        ViewportEvent.ComputeFov.BUS.addListener(event -> {
            if (!event.usedConfiguredFov()) return;
            float amount=zoom.to(ZOOM.enabled ? 1/ZOOM.val("factor") : 1,ZOOM.flag("smooth") ? 160 : 0);
            event.setFOV(event.getFOV()*amount);
        });
        ViewportEvent.RenderFog.BUS.addListener(event -> {
            if (!FOG.enabled || event.getType()!=FogType.NONE) return false;
            float far=FOG.val("range");
            event.setNearPlaneDistance(far*.2f);
            event.setFarPlaneDistance(far);
            int c=FOG.color("color");
            event.getColor().set((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);
            return true;
        });
        RenderBlockScreenEffectEvent.BUS.addListener(event -> RENDER_TWEAKS.enabled && RENDER_TWEAKS.flag("fire")
                && event.getOverlayType()==RenderBlockScreenEffectEvent.OverlayType.FIRE);
    }
    private static void tick() {
        Minecraft mc=Minecraft.getInstance();
        if (level!=mc.level) {
            Config.flush();
            level=mc.level;
            Effects.clear();
            Hud.clear();
            lastSlot=-1;
        }
        if (mc.player!=null && mc.level!=null) {
            Hud.tick();
            Effects.tick();
        }
        Config.tick();
    }
    private static boolean mouse(InputEvent.MouseButton.Pre event) {
        Minecraft mc=Minecraft.getInstance();
        if (mc.player==null || mc.getOverlay()!=null) return false;
        if (mc.screen instanceof ChatScreen && event.getButton()==0) {
            return Hud.drag(event.getAction()==GLFW_PRESS, Draw.mouseX(mc),Draw.mouseY(mc));
        }
        if (mc.screen==null && event.getAction()==GLFW_PRESS) {
            Effects.click(event.getButton());
            toggle(1000+event.getButton());
        }
        return false;
    }
    private static void toggle(int code) {
        if (code<0) return;
        for (Feature f : Feature.ALL) if (f.bind==code) f.toggle();
    }
    public static boolean guard() {
        var mc=Minecraft.getInstance();
        if (!DROP_GUARD.enabled || mc.player==null || mc.screen!=null) return false;
        var stack=mc.player.getMainHandItem();
        if (stack.isEmpty() || (DROP_GUARD.mode("mode")==0 && !stack.isDamageableItem() && !stack.isEnchanted()
                && stack.getRarity()==net.minecraft.world.item.Rarity.COMMON)) return false;
        double now=Draw.time();
        int slot=mc.player.getInventory().getSelectedSlot();
        if (slot==lastSlot && lastItem==stack.getItem() && (now-lastDrop)*1000 < DROP_GUARD.val("duration")) {
            lastSlot=-1;
            return false;
        }
        lastDrop=now;
        lastItem=stack.getItem();
        lastSlot=slot;
        return true;
    }
    public static void projection(Matrix4f projection) {
        if (!ASPECT_RATIO.enabled) return;
        float ratio=switch (ASPECT_RATIO.mode("mode")) {
            case 1 -> 5f/4; case 2 -> 16f/9; case 3 -> 21f/9; default -> 4f/3;
        };
        projection.m00(projection.m11()/ratio);
    }

    public static boolean menu() { return Minecraft.getInstance().screen instanceof ClickGui; }
    public static boolean active() { return !failed && !menu() && Minecraft.getInstance().getOverlay()==null; }
    public static void render(boolean world) {
        var mc=Minecraft.getInstance();
        if (failed || mc.player==null || mc.level==null || mc.getOverlay()!=null || mc.noRender) return;
        if (world && !(AMBIENT.enabled||COLORIZER.enabled||MOTION_BLUR.enabled)) return;
        if (!world && !menu() && (mc.options.hideGui || (mc.screen!=null && !(mc.screen instanceof ChatScreen)))) return;
        try {
            if (!world && !menu()) Hud.prepare();
            Draw.render(world, () -> {
                if (mc.screen instanceof ClickGui ui) ui.draw(Draw.mouseX(mc), Draw.mouseY(mc));
                else {
                    Effects.draw();
                    Hud.draw();
                }
            });
        } catch (RuntimeException e) {
            failed=true;
            LogUtils.getLogger().error("OnlisVisuals: restoring vanilla HUD after rendering failure",e);
        }
    }

    public static void close() {
        Config.flush();
        Draw.close();
        Hands.close();
    }
}
