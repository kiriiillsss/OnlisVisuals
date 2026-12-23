package dev.onlis.visuals;

import java.math.BigDecimal;
import java.util.Locale;

public final class Option {
    public enum Kind { NUMBER, MODE, BOOL, COLOR }
    public final Kind kind;
    public final String key, label, unit;
    public final float min, max, step;
    public final String[] choices;
    public float value;
    public int argb;
    private final float initial;
    private final int original;

    private Option(Kind kind, String key, String label, String unit, float min, float max,
                   float step, float value, int argb, String... choices) {
        this.kind = kind;
        this.key = key;
        this.label = label;
        this.unit = unit;
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = initial = value;
        this.argb = original = argb;
        this.choices = choices;
    }

    static Option num(String key, String label, float min, float max, float step, float value, String unit) {
        return new Option(Kind.NUMBER, key, label, unit, min, max, step, value, 0);
    }

    static Option bool(String key, String label, boolean on) {
        return new Option(Kind.BOOL, key, label, "", 0, 1, 1, on ? 1 : 0, 0);
    }

    static Option rgb(int color) {
        return new Option(Kind.COLOR, "color", "Цвет", "", 0, 0, 1, 0, color | 0xFF000000);
    }

    static Option modes(String... options) {
        return new Option(Kind.MODE, "mode", "Режим", "", 0, options.length - 1, 1, 0, 0, options);
    }

    public void set(float next) {
        if (!Float.isFinite(next)) return;
        float v = min + step * Math.round((Math.clamp(next, min, max) - min) / step);
        v = Math.clamp(Math.round(v * 1000) / 1000f, min, max);
        if (value != v) {
            value = v;
            Config.dirty();
        }
    }

    public void setColor(int next) {
        next |= 0xFF000000;
        if (argb != next) {
            argb = next;
            Config.dirty();
        }
    }

    void reset() {
        if (kind == Kind.COLOR) setColor(original);
        else set(initial);
    }

    public String display() {
        return switch (kind) {
            case COLOR -> String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
            case BOOL -> value != 0 ? "Вкл" : "Выкл";
            case MODE -> choices[(int)value];
            case NUMBER -> {
                String s = new BigDecimal(Float.toString(value)).stripTrailingZeros().toPlainString();
                if (value >= 1000 && value == (int)value) s = s.substring(0, s.length()-3) + " " + s.substring(s.length()-3);
                yield s + (unit.isEmpty() || unit.equals("%") || unit.equals("°") ? "" : " ") + unit;
            }
        };
    }
}
