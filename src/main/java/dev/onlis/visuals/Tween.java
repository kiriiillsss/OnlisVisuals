package dev.onlis.visuals;

/** A target change samples the in-flight value, including when reversed between frames. */
public final class Tween {
    private float from, target;
    private double start, duration;
    private boolean symmetric;
    public Tween(float initial) { snap(initial); }
    public void snap(float value) { from = target = value; duration = 0; }
    public float get() {
        double t = duration == 0 ? 1 : Math.clamp((Draw.time()-start)/duration,0,1);
        if (t >= 1) return target;
        double q = 1-t;
        double f = symmetric ? (t < .5 ? 4*t*t*t : 1-4*q*q*q) : 1-q*q*q;
        return from + (target-from)*(float)f;
    }
    private float animate(float next, int millis, boolean inOut) {
        if (millis <= 0) snap(next);
        if (target != next) {
            from = get();
            target = next;
            duration = millis / 1000.0;
            start = Draw.time();
            symmetric = inOut;
        }
        return get();
    }
    public float to(float next, int millis) { return animate(next,millis,false); }
    public float ease(float next, int millis) { return animate(next,millis,true); }
}
