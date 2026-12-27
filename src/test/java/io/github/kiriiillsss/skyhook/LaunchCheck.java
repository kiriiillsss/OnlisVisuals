package io.github.kiriiillsss.skyhook;

public final class LaunchCheck {
    public static void main(String[] args) {
        int cases = 0;
        for (boolean ground : new boolean[]{true, false}) {
            for (int height = -32; height <= 32; ++height) {
                for (int d = 0; d*d + height*height <= 1024; ++d) {
                    Launch motion = Launch.toward(-0.6*d, height, 0.8*d, ground);
                    double speed = Math.hypot(motion.x(), motion.z());
                    if (!(speed <= 3.75001 && motion.y() >= .72 && motion.y() <= 3.0))
                        throw new AssertionError("Speed out of bounds " + motion);
                    if (d == 0 ? speed != 0 : motion.x() >= 0 || motion.z() <= 0 ||
                            Math.abs(.8*motion.x() + .6*motion.z()) > 1e-8)
                        throw new AssertionError("Wrong direction " + motion);
                    double top = 0;
                    for (double v = motion.y(); v > 0; v = (v - .08)*.98) top += v;
                    if (top < Math.max(3, height+1.6))
                        throw new AssertionError("Not enough lift at height " + height);
                    ++cases;
                }
            }
        }
        System.out.println(cases + " launch checks passed.");
    }
}
