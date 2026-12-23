package dev.onlis.visuals;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static dev.onlis.visuals.Feature.*;
import static dev.onlis.visuals.WorldProjection.visible;

/** Client-thread event state. Combat and collision objects are observed only. */
public final class Effects {
    public static LivingEntity target;
    public static double attackTime = -1000;
    public static int combo;

    private record Hit(float health, double time, boolean confirmed) {}
    private record Totems(String label, int count, double time) {}
    private record Damage(Vec3 origin, String text, double time) {}
    private record Bubble(Vec3 origin, Vec3 drift, double time, float radius) {}

    private static final ArrayDeque<Double> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static final ArrayList<LivingEntity> candidates = new ArrayList<>();
    private static final LinkedHashMap<LivingEntity, Hit> pending = new LinkedHashMap<>();
    private static final LinkedHashMap<LivingEntity, Totems> pops = new LinkedHashMap<>();
    private static final ArrayDeque<Damage> numbers = new ArrayDeque<>();
    private static final ArrayDeque<Bubble> bubbles = new ArrayDeque<>();
    private static LocalPlayer player;
    private static LivingEntity lastVictim;
    private static int hitTick = -1;
    private static double hitTime = -1000;

    private Effects() {}

    public static void clear() {
        target = lastVictim = player = null;
        attackTime = hitTime = -1000;
        hitTick = -1;
        combo = 0;
        left.clear();
        right.clear();
        pending.clear();
        candidates.clear();
        pops.clear();
        numbers.clear();
        bubbles.clear();
        WorldTrails.clear();
        Trajectory.clear();
        WorldProjection.clear();
    }

    public static void click(int button) {
        if (button != 0 && button != 1) return;
        ArrayDeque<Double> clicks = button == 0 ? left : right;
        clicks.addLast(Draw.time());
        if (clicks.size() > 256) clicks.removeFirst();
    }

    public static int cps(int button) {
        if (button != 0 && button != 1) return 0;
        ArrayDeque<Double> clicks = button == 0 ? left : right;
        double cutoff = Draw.time() - 1;
        while (!clicks.isEmpty() && clicks.getFirst() <= cutoff) clicks.removeFirst();
        return clicks.size();
    }

    private static float health(LivingEntity who) {
        return who.getHealth() + who.getAbsorptionAmount();
    }

    /** A local swing can identify the HUD target immediately, even before a server round trip. */
    public static void attack(LivingEntity victim) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || victim == null || self == victim || victim.level() != self.level() ||
                !victim.isAlive() || victim.isSpectator() || victim.isInvisibleTo(self)) return;
        target = victim;
        attackTime = Draw.time();
        if (DAMAGE_NUMBERS.enabled || KILL_EFFECT.enabled) {
            pending.putIfAbsent(victim, new Hit(health(victim), attackTime, false));
            if (pending.size() > 32) pending.pollFirstEntry();
        }
    }

    /** Called after vanilla handles an incoming damage event, on the client thread. */
    public static void damage(ClientboundDamageEventPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (self == null || mc.level == null) return;
        if (packet.entityId() == self.getId()) {
            combo = 0;
            lastVictim = null;
            return;
        }
        if (packet.sourceCauseId() != self.getId() ||
                !(mc.level.getEntity(packet.entityId()) instanceof LivingEntity victim) ||
                victim.isInvisibleTo(self) || victim.isSpectator() ||
                !visible(self.getEyePosition(), victim.getBoundingBox().getCenter())) return;

        double now = Draw.time();
        // A sweeping attack can produce several damage packets on the same tick.
        if (hitTick != self.tickCount) {
            hitTick = self.tickCount;
            combo = lastVictim == victim && now - hitTime < 2 ? combo + 1 : 1;
            hitTime = now;
            lastVictim = victim;
            if (HIT_SOUND.enabled) playSound(mc.level, self);
        }
        if (target == victim || target == null || now - attackTime > 0.25 || packet.sourceDirectId() != self.getId()) {
            target = victim;
            attackTime = now;
        }
        if (DAMAGE_NUMBERS.enabled || KILL_EFFECT.enabled) {
            Hit prior = pending.get(victim);
            float before = prior != null && !prior.confirmed ? prior.health : health(victim);
            pending.put(victim, new Hit(before, now, true));
            if (pending.size() > 32) pending.pollFirstEntry();
        }
        if (HIT_PARTICLES.enabled) particles(mc.level, victim, HIT_PARTICLES);
        if (HIT_BUBBLE.enabled) spawnBubbles(victim, now);
    }

    public static void totem(LivingEntity who) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (!TOTEM_TRACKER.enabled || self == null || who == null || who.level() != self.level()) return;
        if (who != self && (who.isInvisibleTo(self) || self.distanceToSqr(who) > 48 * 48 ||
                !visible(self.getEyePosition(), who.getBoundingBox().getCenter()))) return;
        Totems previous = pops.get(who);
        int count = previous == null ? 1 : previous.count + 1;
        pops.putLast(who, new Totems("Тотем × " + count, count, Draw.time()));
        if (pops.size() > 32) pops.pollFirstEntry();
    }

    private static void playSound(ClientLevel level, LocalPlayer self) {
        float volume = HIT_SOUND.val("volume") * 0.01f;
        if (volume <= 0) return;
        SoundEvent sound = switch (HIT_SOUND.mode("mode")) {
            case 1 -> SoundEvents.BELL_BLOCK;
            case 2 -> SoundEvents.UI_BUTTON_CLICK.value();
            case 3 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            default -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        level.playLocalSound(self.getX(), self.getY(), self.getZ(), sound, SoundSource.PLAYERS, volume, 1.15f, false);
    }

    private static void particles(ClientLevel level, LivingEntity victim, Feature feature) {
        boolean death = feature == KILL_EFFECT;
        int count = (int) feature.val("count");
        int mode = feature.mode("mode");
        ParticleOptions particle = death ? switch (mode) {
            case 1 -> ParticleTypes.FIREWORK;
            case 2 -> ParticleTypes.TOTEM_OF_UNDYING;
            default -> ParticleTypes.SOUL;
        } : switch (mode) {
            case 1 -> ParticleTypes.HEART;
            case 2 -> ParticleTypes.END_ROD;
            default -> ParticleTypes.ELECTRIC_SPARK;
        };
        AABB box = victim.getBoundingBox();
        Vec3 center = box.getCenter();
        if (death && mode == 1) {
            level.addParticle(ColorParticleOption.create(ParticleTypes.FLASH, 0xffffe8be),
                    center.x, center.y, center.z, 0, 0, 0);
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            double angle = (i + rng.nextDouble()) * (2 * Math.PI / count);
            double radius = box.getXsize() * rng.nextDouble(0.25, 0.65);
            double speed = rng.nextDouble(0.035, death ? 0.25 : 0.105);
            double dx = Math.cos(angle), dz = Math.sin(angle);
            level.addParticle(particle, center.x + radius * dx, center.y + rng.nextDouble(-0.3, 0.4) * box.getYsize(),
                    center.z + radius * dz, speed * dx, rng.nextDouble(0.01, death ? 0.24 : 0.12), speed * dz);
        }
    }

    private static void spawnBubbles(LivingEntity victim, double now) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vec3 center = victim.getBoundingBox().getCenter();
        int count = (int) HIT_BUBBLE.val("count");
        for (int i = 0; i < count; i++) {
            double angle = (i + rng.nextDouble()) * (2 * Math.PI / count);
            double r = rng.nextDouble(0.35, 0.86);
            Vec3 drift = new Vec3(r * Math.cos(angle), rng.nextDouble(0.4, 1.25), r * Math.sin(angle));
            bubbles.addLast(new Bubble(center.add(drift.scale(0.15)), drift, now, rng.nextFloat(4, 11)));
            if (bubbles.size() > 48) bubbles.removeFirst();
        }
    }

    /** The health metadata often follows the damage packet. Wait for the synchronized value. */
    private static void checkDamage(ClientLevel level, double now) {
        if (!DAMAGE_NUMBERS.enabled && !KILL_EFFECT.enabled) {
            pending.clear();
            return;
        }
        var iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Hit hit = entry.getValue();
            LivingEntity victim = entry.getKey();
            float loss = hit.health - health(victim);
            boolean dead = victim.isDeadOrDying();
            if (hit.confirmed && (loss > 0.001f || dead)) {
                if (loss > 0.001f && DAMAGE_NUMBERS.enabled) {
                    int tenths = Math.round(loss * 10);
                    String amount = tenths == 0 ? "<0.1" : tenths % 10 == 0 ? Integer.toString(tenths / 10) : Float.toString(tenths / 10f);
                    Vec3 anchor = victim.position().add(0, victim.getBbHeight() * 0.87, 0);
                    numbers.addLast(new Damage(anchor, amount, now));
                    if (numbers.size() > 24) numbers.removeFirst();
                }
                if (dead && KILL_EFFECT.enabled) particles(level, victim, KILL_EFFECT);
                iterator.remove();
            } else if (victim.isRemoved() || now - hit.time > (hit.confirmed ? 0.65 : 1.25)) {
                iterator.remove();
            }
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || player != null && player != mc.player) clear();
        if (mc.level == null || mc.player == null) return;
        player = mc.player;
        if (mc.isPaused()) return;
        double now = Draw.time();
        if (now - hitTime >= 2 || !player.isAlive()) {
            combo = 0;
            lastVictim = null;
        }
        if (target != null && (now - attackTime > 10.3 || target.isRemoved() ||
                target.isInvisibleTo(player) || target.level() != mc.level)) target = null;
        if (!pending.isEmpty()) checkDamage(mc.level, now);
        if (!pops.isEmpty()) {
            double cutoff = now - TOTEM_TRACKER.val("duration");
            pops.entrySet().removeIf(e -> !TOTEM_TRACKER.enabled || !e.getKey().isAlive() || e.getValue().time < cutoff);
        }
        while (!numbers.isEmpty() && (!DAMAGE_NUMBERS.enabled ||
                now - numbers.getFirst().time >= DAMAGE_NUMBERS.val("duration") * 0.001)) numbers.removeFirst();
        while (!bubbles.isEmpty() && (!HIT_BUBBLE.enabled ||
                now - bubbles.getFirst().time >= HIT_BUBBLE.val("duration") * 0.001)) bubbles.removeFirst();

        Camera camera = mc.gameRenderer.getMainCamera();
        WorldTrails.tick(player, camera, now);
        candidates.clear();
        if (!HIT_BOXES.enabled && !PROJECTILE_TRAILS.enabled) return;
        double range = HIT_BOXES.val("range");
        boolean playersOnly = HIT_BOXES.flag("players");
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (PROJECTILE_TRAILS.enabled && entity instanceof Projectile projectile) {
                WorldTrails.observe(projectile, player, camera, now);
            }
            if (HIT_BOXES.enabled && entity instanceof LivingEntity living && living != player &&
                    (!playersOnly || living instanceof Player) && living.isAlive() && !living.isSpectator() &&
                    player.distanceToSqr(living) <= range * range && !living.isInvisibleTo(player)) candidates.add(living);
        }
        if (candidates.size() > 32) candidates.sort(Comparator.comparingDouble(player::distanceToSqr));
    }

    private static boolean worldEffects() {
        return HIT_BOXES.enabled || TARGET_ESP.enabled || DEATH_MARKER.enabled || TOTEM_TRACKER.enabled ||
                TRAILS.enabled || PROJECTILE_TRAILS.enabled || JUMP_CIRCLES.enabled || HALO.enabled ||
                PREDICTION.enabled || HIT_BUBBLE.enabled || DAMAGE_NUMBERS.enabled;
    }

    public static void capture(Matrix4f view, Matrix4f projection) {
        if (worldEffects()) WorldProjection.capture(view, projection);
    }

    public static void draw() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        double now = Draw.time();
        Camera camera = mc.gameRenderer.getMainCamera();
        if (worldEffects() && WorldProjection.begin(camera)) {
            WorldTrails.draw(mc.player, camera, now);
            if (PREDICTION.enabled) Trajectory.draw(mc.level, mc.player);
            if (HIT_BOXES.enabled) CombatOverlay.boxes(candidates, mc.player);
            if (TARGET_ESP.enabled && target != null) CombatOverlay.target(target, now, now - attackTime);
            if (DEATH_MARKER.enabled) CombatOverlay.death(mc.player);
            if (HIT_BUBBLE.enabled) {
                for (Bubble b : bubbles) CombatOverlay.bubble(b.origin, b.drift, b.radius, now - b.time);
            }
            if (DAMAGE_NUMBERS.enabled) {
                for (Damage d : numbers) CombatOverlay.damage(d.origin, d.text, now - d.time);
            }
            if (TOTEM_TRACKER.enabled) {
                for (var entry : pops.entrySet()) {
                    Totems pop = entry.getValue();
                    CombatOverlay.totem(entry.getKey(), mc.player, pop.label, now - pop.time);
                }
            }
        }
        if (HIT_MARKER.enabled) CombatOverlay.marker(now - hitTime);
    }
}
