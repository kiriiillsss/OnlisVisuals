package dev.onlis.visuals;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

import static dev.onlis.visuals.Feature.*;
import static dev.onlis.visuals.WorldProjection.*;

/** Fixed-rate samples for motion paths. Interpolate the leading segment at render time. */
final class WorldTrails {
    private static final int MAX_PROJECTILES = 16;
    private static final Map<Projectile, Path> projectiles = new IdentityHashMap<>();
    private static final Path playerPath = new Path();
    private static final ArrayDeque<Sample> jumps = new ArrayDeque<>();
    private static final Vector2f start = new Vector2f(), end = new Vector2f();
    private static Vec3 ground;

    private WorldTrails() {}

    static void clear() {
        projectiles.clear();
        jumps.clear();
        playerPath.points.clear();
        ground = null;
    }

    static void tick(LocalPlayer player, Camera camera, double now) {
        if (JUMP_CIRCLES.enabled && player.isAlive() && !player.isSpectator()) {
            double duration = JUMP_CIRCLES.val("duration") * 0.001;
            while (!jumps.isEmpty() && now - jumps.getFirst().time >= duration) jumps.removeFirst();
            if (ground != null && !player.onGround() && !player.isPassenger() && !player.isInWater()
                    && !player.getAbilities().flying && player.getY() - ground.y > 0.1
                    && ground.distanceToSqr(player.position()) < 4) {
                jumps.addLast(new Sample(ground.add(0, 0.025, 0), now));
            }
            ground = player.onGround() ? player.position() : null;
        } else {
            jumps.clear();
            ground = null;
        }

        if (TRAILS.enabled && player.isAlive() && !player.isSpectator()) {
            playerPath.expire(now - TRAILS.val("duration") * 0.001);
            playerPath.sample(player, camera, now);
        } else playerPath.points.clear();

        if (PROJECTILE_TRAILS.enabled && !projectiles.isEmpty()) {
            double cutoff = now - PROJECTILE_TRAILS.val("duration") * 0.001;
            projectiles.values().removeIf(path -> path.expire(cutoff));
        } else if (!PROJECTILE_TRAILS.enabled) projectiles.clear();
    }

    static void observe(Projectile projectile, LocalPlayer player, Camera camera, double now) {
        if (projectile.isRemoved() || projectile.isInvisibleTo(player) || projectile.distanceToSqr(player) > 48 * 48 ||
                projectile.position().distanceToSqr(projectile.oldPosition()) < 0.0001) return;
        Path path = projectiles.get(projectile);
        if (path == null) {
            if (projectiles.size() >= MAX_PROJECTILES) return;
            projectiles.put(projectile, path = new Path());
        }
        path.sample(projectile, camera, now);
    }

    static void draw(LocalPlayer player, Camera camera, double now) {
        if (TRAILS.enabled) playerPath.draw(player, TRAILS, camera, now);
        if (PROJECTILE_TRAILS.enabled) {
            for (var entry : projectiles.entrySet()) {
                entry.getValue().draw(entry.getKey(), PROJECTILE_TRAILS, camera, now);
            }
        }
        if (JUMP_CIRCLES.enabled) {
            for (Sample jump : jumps) {
                float t = (float) ((now - jump.time) * 1000 / JUMP_CIRCLES.val("duration"));
                if (t < 0 || t >= 1 || !visible(jump.position)) continue;
                float fade = 1 - t * t;
                float radius = JUMP_CIRCLES.val("radius") * (1 - (1 - t) * (1 - t) * (1 - t));
                int color = JUMP_CIRCLES.color("color");
                ring(jump.position, radius, 6 * fade + 1, Draw.alpha(color, fade * 0.13f));
                ring(jump.position, radius, 2 * fade + 0.5f, Draw.alpha(color, fade));
            }
        }
        if (HALO.enabled && camera.isDetached() && player.isAlive() && !player.isSpectator() && !player.isInvisible()) {
            Vec3 center = player.getPosition(partialTick).add(0, player.getBbHeight() + 0.26 + 0.04 * Math.sin(now * 3), 0);
            if (visible(center)) {
                float radius = HALO.val("radius");
                int color = HALO.color("color");
                ring(center, radius, 8, Draw.alpha(color, 0.14f));
                ring(center, radius, 2.5f, color);
            }
        }
    }

    private static final class Sample {
        final Vec3 position;
        final double time;
        Vec3 lastEye;
        boolean inView;

        Sample(Vec3 position, double time) {
            this.position = position;
            this.time = time;
        }

        // A wall that comes between the viewer and an old sample must hide that part of the trail.
        boolean inView(Vec3 eye) {
            if (lastEye == null || lastEye.distanceToSqr(eye) > 0.0625) {
                lastEye = eye;
                inView = visible(eye, position);
            }
            return inView;
        }
    }

    private static final class Path {
        final ArrayDeque<Sample> points = new ArrayDeque<>();
        int headTick;

        boolean expire(double cutoff) {
            while (!points.isEmpty() && points.getFirst().time < cutoff) points.removeFirst();
            return points.isEmpty();
        }

        void sample(Entity entity, Camera camera, double now) {
            Vec3 position = entity.position().add(0, height(entity), 0);
            if (!points.isEmpty()) {
                double gap = points.getLast().position.distanceToSqr(position);
                if (gap < 0.0001) return;
                if (gap > 64 || now - points.getLast().time > 0.2) points.clear();
            }
            Sample head = new Sample(position, now);
            if (!head.inView(camera.position())) {
                points.clear();
                return;
            }
            headTick = entity.tickCount;
            points.addLast(head);
            if (points.size() > 64) points.removeFirst();
        }

        private double height(Entity entity) {
            return entity instanceof Projectile ? entity.getBbHeight() * 0.5 : 0.18;
        }

        void draw(Entity entity, Feature feature, Camera camera, double now) {
            if (points.size() < 2) return;
            float lifetime = feature.val("duration") * 0.001f;
            int color = feature.color("color");
            boolean previous = false;
            for (Sample sample : points) {
                float fade = 1f - (float) (now - sample.time) / lifetime;
                if (fade <= 0) continue;
                Vec3 pos = sample.position;
                if (sample == points.getLast() && headTick == entity.tickCount && !entity.isRemoved()) {
                    pos = entity.getPosition(partialTick).add(0, height(entity), 0);
                }
                boolean next = project(pos, end) && sample.inView(camera.position());
                if (previous && next) {
                    float width = 0.7f + fade * (feature == TRAILS ? 3f : 1.6f);
                    line(start, end, width * 2.7f, Draw.alpha(color, fade * 0.12f));
                    line(start, end, width, Draw.alpha(color, fade * 0.95f));
                }
                start.set(end);
                previous = next;
            }
        }
    }
}
