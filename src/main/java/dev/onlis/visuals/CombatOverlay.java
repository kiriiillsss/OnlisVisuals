package dev.onlis.visuals;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

import static dev.onlis.visuals.Feature.*;
import static dev.onlis.visuals.WorldProjection.*;

/** Projected visual guides. No entity bounds, pick results or game options are modified. */
final class CombatOverlay {
    private static final Vector2f point = new Vector2f();
    private static final Vector2f[] corners = new Vector2f[8];
    private static float minX, minY, maxX, maxY;
    private static int lastDistance = -1;
    private static String distanceText;

    static {
        for (int i = 0; i < corners.length; i++) corners[i] = new Vector2f();
    }

    private CombatOverlay() {}

    private static float ease(double t) {
        float s = (float) Math.clamp(1 - t, 0, 1);
        return 1 - s * s * s;
    }

    private static void label(String text, float x, float y, float size, int color, float alpha) {
        float left = x - Draw.measure(text, size) * 0.5f;
        Draw.text(text, left + 1, y + 1.3f, size, Draw.alpha(0xb0000000, alpha));
        Draw.text(text, left, y, size, Draw.alpha(color, alpha));
    }

    private static boolean projectBox(AABB box) {
        minX = minY = Float.POSITIVE_INFINITY;
        maxX = maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < corners.length; i++) {
            Vector2f p = corners[i];
            if (!project((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY,
                    (i & 4) == 0 ? box.minZ : box.maxZ, p)) return false;
            minX = Math.min(minX, p.x);
            maxX = Math.max(maxX, p.x);
            minY = Math.min(minY, p.y);
            maxY = Math.max(maxY, p.y);
        }
        return maxX > 0 && maxY > 0 && minX < Draw.width() && minY < Draw.height();
    }

    static void boxes(List<LivingEntity> candidates, LocalPlayer player) {
        int color = Draw.alpha(HIT_BOXES.color("color"), 0.82f);
        int count = 0;
        for (LivingEntity entity : candidates) {
            if (!entity.isAlive() || entity.isInvisibleTo(player)) continue;
            AABB box = bounds(entity);
            if (!projectBox(box) || !visible(box.getCenter())) continue;
            // Each bit chooses one face. Flipping one bit walks exactly one physical edge.
            for (int i = 0; i < 8; i++) {
                for (int bit = 1; bit <= 4; bit <<= 1) {
                    if ((i & bit) == 0) line(corners[i], corners[i | bit], 1.3f, color);
                }
            }
            if (++count == 32) break;
        }
    }

    static void target(LivingEntity entity, double now, double age) {
        double remaining = TARGET_ESP.val("duration") - age;
        if (remaining <= 0 || !entity.isAlive() || entity.isInvisibleTo(Minecraft.getInstance().player)) return;
        AABB box = bounds(entity);
        if (!projectBox(box) || !visible(box.getCenter())) return;
        int color = Draw.alpha(TARGET_ESP.color("color"), ease(remaining / 0.22));
        if (TARGET_ESP.mode("mode") == 1) {
            double height = box.getYsize() * (0.5 + 0.42 * Math.sin(now * 3.2));
            Vec3 center = box.getBottomCenter().add(0, height, 0);
            double radius = Math.max(box.getXsize(), box.getZsize()) * 0.78;
            ring(center, radius, 6, Draw.alpha(color, 0.16f));
            ring(center, radius, 2, color);
            return;
        }
        float step = Math.clamp(Math.min(maxX - minX, maxY - minY) * 0.23f, 4f, 22f);
        for (int i = 0; i < 4; i++) {
            float dx = (i & 1) == 0 ? step : -step, dy = i < 2 ? step : -step;
            float x = dx > 0 ? minX - 3 : maxX + 3;
            float y = dy > 0 ? minY - 3 : maxY + 3;
            Draw.line(x, y, x + dx, y, 2.2f, color);
            Draw.line(x, y, x, y + dy, 2.2f, color);
        }
    }

    static void marker(double age) {
        float t = (float) (age * 1000 / HIT_MARKER.val("duration"));
        if (t < 0 || t >= 1) return;
        float x = Draw.width() * 0.5f, y = Draw.height() * 0.5f;
        float size = HIT_MARKER.val("size");
        float gap = 4 + 3 * ease(t);
        int color = Draw.alpha(HIT_MARKER.color("color"), 1 - t * t);
        for (int i = 0; i < 4; i++) {
            int dx = (i & 1) == 0 ? -1 : 1, dy = i < 2 ? -1 : 1;
            float px = x + dx * gap, py = y + dy * gap;
            Draw.line(px, py, px + dx * size, py + dy * size, 1.9f, color);
        }
    }

    static void damage(Vec3 origin, String text, double age) {
        float t = (float) (age * 1000 / DAMAGE_NUMBERS.val("duration"));
        if (t < 0 || t >= 1) return;
        Vec3 anchor = origin.add(0, 0.58 * t, 0);
        if (!project(anchor, point) || !onScreen(point, 30) || !visible(anchor)) return;
        float appear = ease(age / 0.12);
        float size = DAMAGE_NUMBERS.val("size") * (0.8f + appear * 0.2f);
        label(text, point.x, point.y - 12 * ease(t), size, DAMAGE_NUMBERS.color("color"),
                appear * ease((1 - t) / 0.38));
    }

    static void bubble(Vec3 origin, Vec3 drift, float radius, double age) {
        float t = (float) (age * 1000 / HIT_BUBBLE.val("duration"));
        if (t < 0 || t >= 1) return;
        float outward = ease(t);
        Vec3 pos = origin.add(drift.x * outward, drift.y * t, drift.z * outward);
        if (!project(pos, point) || !onScreen(point, 14) || !visible(pos)) return;
        float r = radius * ease(t / 0.24);
        int color = Draw.alpha(HIT_BUBBLE.color("color"), ease((1 - t) / 0.48));
        float x = point.x, y = point.y;
        Draw.circle(x, y, r, Draw.alpha(color, 0.22f));
        Draw.glow(x - r, y - r, r * 2, r * 2, r, r, Draw.alpha(color, 0.2f));
        Draw.circle(x - r * 0.36f, y - r * 0.4f, r * 0.21f, color);
    }

    static void totem(LivingEntity who, LocalPlayer self, String text, double age) {
        double remaining = TOTEM_TRACKER.val("duration") - age;
        if (remaining <= 0 || !who.isAlive()) return;
        if (who == self) {
            point.set(Draw.width() * 0.5f, Draw.height() * 0.66f);
        } else {
            if (who.isInvisibleTo(self) || who.distanceToSqr(self) > 48 * 48) return;
            Vec3 aboveHead = who.getPosition(partialTick).add(0, who.getBbHeight() + 0.65, 0);
            if (!project(aboveHead, point) || !onScreen(point, 32) || !visible(bounds(who).getCenter()) || !visible(aboveHead)) return;
        }
        label(text, point.x, point.y, 17, TOTEM_TRACKER.color("color"), ease(age / 0.18) * ease(remaining / 0.24));
    }

    static void death(LocalPlayer player) {
        GlobalPos last = player.getLastDeathLocation().orElse(null);
        if (!player.isAlive() || last == null || !last.dimension().equals(player.level().dimension())) return;
        Vec3 pos = Vec3.atCenterOf(last.pos());
        waypoint(pos, point);
        int color = DEATH_MARKER.color("color");
        Draw.icon("location", point.x - 10, point.y - 10, 20, color);
        if (DEATH_MARKER.flag("distance")) {
            int distance = (int) Math.round(player.getPosition(partialTick).distanceTo(pos));
            if (lastDistance != distance) {
                lastDistance = distance;
                distanceText = distance + " м";
            }
            label(distanceText, point.x, point.y + 19, 16, color, 1);
        }
    }
}
