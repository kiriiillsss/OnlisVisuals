package io.github.kiriiillsss.skyhook;

/** A single impulse, in blocks per tick. No position changes or ongoing steering. */
public record Launch(double x, double y, double z) {
    public static Launch toward(double dx, double dy, double dz, boolean grounded) {
        double distance = Math.hypot(dx, dz);
        // Aim to clear the lip of the wall. Solve for vertical speed using
        // normal Minecraft gravity and air drag, allowing a little extra height.
        double height = Math.max(3.0, dy + 1.65);
        double speed = 0.72;
        int ticks = 1;
        for (; speed < 3.0; speed += 0.025) {
            double top = 0;
            ticks = 0;
            for (double v = speed; v > 0; v = (v - 0.08) * 0.98) {
                top += v;
                ticks++;
            }
            if (top >= height) break;
        }
        // A ground launch loses more lateral speed on the first tick.
        // On tall walls reach the face early and slide up with the remaining lift.
        int travel = Math.min(ticks, 10);
        double glide = 1.0 + (grounded ? 0.546 : 0.91)
                * (1.0 - Math.pow(0.91, travel - 1)) / 0.09;
        double scale = distance < 1e-6 ? 0.0
                : Math.min(3.75, (distance + 0.85) / glide) / distance;
        return new Launch(dx * scale, Math.min(speed, 3.0), dz * scale);
    }
}
