package dev.onlis.visuals;

import dev.onlis.visuals.ClickGui.Input;

import java.awt.Color;
import java.util.Locale;
import java.util.function.IntConsumer;

import static dev.onlis.visuals.ClickGui.*;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;

/** Appearance sheet and the shared preset bar. All coordinates here are in the sheet's own space. */
final class ThemeEditor {
    private static final int[] COLORS = {
            0xfff1f3f6, 0xff7cb8ff, 0xffff6e75, 0xff7cd9ac,
            0xffffa964, 0xfffa96c3, 0xfff8d874, 0xffb49af5
    };
    private static final String[] LABELS = {"Меню", "HUD", "Размытие", "Сила свечения", "Радиус", "Масштаб"};
    private static final String[] UNITS = {"%", "%", " px", "%", " px", "%"};
    private static final int[] MIN = {5, 5, 0, 0, 0, 50}, MAX = {100, 100, 24, 100, 18, 120};
    private static final float SCALE = 1920f / 1117, AXIS = 602, RAIL = 644, LENGTH = 138;
    private final ClickGui gui;
    private final Input hex;
    private final Picker picker = new Picker(ThemeEditor::setAccent);
    private final Tween glow = new Tween(Config.glowing ? 1 : 0), glowPress = new Tween(0);
    private final Tween paletteHover = new Tween(0);
    private final Tween[] swatchHover = new Tween[COLORS.length], selected = new Tween[COLORS.length];
    private final Tween[] barHover = new Tween[LABELS.length];
    private final String[] values = new String[LABELS.length];
    private final int[] lastValues = new int[LABELS.length];
    private final View strip = new View();
    private float stripWidth, stripHeight, first, spacing, size, paletteOpacity;
    private float renderedScale, sizeLimit;
    private int lastAccent;
    private String code = "";

    ThemeEditor(ClickGui gui) {
        this.gui = gui;
        hex = gui.new Input(true, text -> {
            if (text.length() == 6) setAccent(0xff000000 | Integer.parseInt(text, 16));
        });
        for (int i = 0; i < COLORS.length; ++i) {
            swatchHover[i] = new Tween(0);
            selected[i] = new Tween(Config.accent == COLORS[i] ? 1 : 0);
        }
        for (int i = 0; i < LABELS.length; ++i) barHover[i] = new Tween(0);
    }

    private static void setAccent(int argb) {
        if (argb == Config.accent) return;
        Config.accent = argb;
        Config.dirty();
    }

    void layout(View view, float mix, float shown) {
        renderedScale = Config.scale;
        sizeLimit = Math.min(Draw.width() / 546, Draw.height() / 425);
        float animation = (.956f + .044f * shown) * (.955f + .045f * mix);
        float s = Math.min(SCALE, sizeLimit) * animation;
        float center = Math.min(Draw.height() / 2 + 86.5f * s, Draw.height() - 236.5f * s);
        view.set(Draw.width() / 2, center, AXIS, 409.5f, s);
    }

    void swatches(View menu, View editor, float mix, float shown, float mouseX, float mouseY) {
        float y = lerp(menu.top + 676.5f * menu.scale, editor.top + 616 * editor.scale, mix);
        stripWidth = lerp(292, 224, mix);
        stripHeight = lerp(41, 36, mix);
        first = lerp(24, 14, mix);
        spacing = lerp(30.3f, 28, mix);
        size = lerp(9.5f, 8.5f, mix);
        paletteOpacity = 1 - unit(mix * 2);
        strip.set(Draw.width() / 2, y, stripWidth / 2, stripHeight / 2, lerp(menu.scale, editor.scale, mix));
        float mx = strip.x(mouseX), my = strip.y(mouseY), cy = stripHeight / 2;
        strip.push(shown);
        Draw.panel(0, 0, stripWidth, stripHeight, radius(lerp(12, 10, mix)), panelColor());
        for (int i = 0; i < COLORS.length; ++i) {
            float cx = first + i * spacing;
            boolean hot = inside(mx, my, cx - spacing / 2, 0, spacing, stripHeight);
            float r = size + .85f * swatchHover[i].to(hot ? 1 : 0, 100);
            float ring = selected[i].to(COLORS[i] == Config.accent ? 1 : 0, 220);
            if (ring > 0) {
                Draw.circle(cx, cy, r + 2.9f, Draw.alpha(TEXT, ring));
                Draw.circle(cx, cy, r + 1.7f, Draw.alpha(0xff171a1e, ring));
            }
            Draw.circle(cx, cy, r, COLORS[i]);
        }
        if (paletteOpacity > 0) {
            float cx = stripWidth - 20;
            float over = paletteHover.to(inside(mx, my, cx - 16, 0, 34, stripHeight) ? 1 : 0, 100);
            Draw.round(cx - 18, cy - 9, 1, 18, .5f, Draw.alpha(0x36ffffff, paletteOpacity));
            float diameter = 17 + over;
            Draw.icon("palette", cx - diameter / 2, cy - diameter / 2, diameter,
                    Draw.alpha(Draw.mix(TEXT, Draw.accent(), over), paletteOpacity));
        }
        Draw.pop();
    }

    boolean clickSwatch(float x, float y, int button) {
        float mx = strip.x(x), my = strip.y(y);
        if (!inside(mx, my, 0, 0, stripWidth, stripHeight)) return false;
        if (button == GLFW_MOUSE_BUTTON_LEFT) {
            int index = Math.round((mx - first) / spacing);
            if (index >= 0 && index < COLORS.length && Math.abs(my - stripHeight / 2) <= size + 4) {
                setAccent(COLORS[index]);
            } else if (paletteOpacity > 0 && mx >= stripWidth - 38) {
                gui.editTheme(true);
            }
        }
        return true;
    }

    void draw(float mx, float my) {
        Draw.panel(356, 233, 507, 353, radius(11), panelColor());
        Draw.icon("palette", 382, 248, 14, TEXT);
        Draw.bold("Оформление", 405, 255, 14, TEXT);
        Draw.round(618, 281, .8f, 269, .4f, 0x2bffffff);
        Draw.bold("Тема", 379, 292, 11, TEXT);
        picker.draw(Config.accent, 379, 313, 214, 115, 15);
        if (lastAccent != Config.accent) {
            lastAccent = Config.accent;
            code = Integer.toHexString(lastAccent).substring(2).toUpperCase(Locale.ROOT);
        }
        hex.sync(code);
        Draw.text("HEX", 379, 482.5f, 9.5f, MUTED);
        Draw.round(410, 474, 155, 17, radius(4), 0x7d080b0f);
        Draw.text("#", 418, 482.5f, 9.5f, TEXT);
        hex.draw(418 + Draw.measure("#", 9.5f), 482.5f, 130, 9.5f, "");
        Draw.round(575, 474, 18, 17, radius(4), Config.accent);

        float width = Math.max(1, Hud.watermarkWidth(true));
        Draw.push(741, 291, 212 / width, 1);
        Hud.watermark(0, 0, true);
        Draw.pop();

        for (int i = 0; i < LABELS.length; ++i) {
            float y = 348 + 38.5f * i;
            int value = value(i);
            if (values[i] == null || lastValues[i] != value) {
                lastValues[i] = value;
                values[i] = value + UNITS[i];
            }
            Draw.text(LABELS[i], RAIL, y - 15, 9.5f, TEXT);
            float over = barHover[i].to(inside(mx, my, RAIL - 5, y - 9, LENGTH + 10, 18) ? 1 : 0, 100);
            slider(RAIL, y, LENGTH, (float)(value - MIN[i]) / (MAX[i] - MIN[i]), over);
            rightText(values[i], 833, y, 9.3f, TEXT);
        }
        Draw.text("Свечение", RAIL, 557, 9.5f, TEXT);
        toggle(811, 557, 22, glow.ease(Config.glowing ? 1 : 0, 150), glowPress.to(0, 80));
    }

    void click(float mx, float my, int button, Input previous, boolean twice) {
        if (!inside(mx, my, 356, 233, 507, 353)) {
            gui.editTheme(false);
            return;
        }
        if (button != GLFW_MOUSE_BUTTON_LEFT) return;
        if (inside(mx, my, 410, 471, 155, 23)) {
            hex.click(mx, twice || previous != hex);
        } else if (inside(mx, my, RAIL - 4, 549, 201, 18)) {
            Config.glowing = !Config.glowing;
            glowPress.snap(1);
            Config.dirty();
        } else if (!picker.click(gui, mx, my)) {
            for (int i = 0; i < LABELS.length; ++i) {
                if (inside(mx, my, RAIL - 5, 339 + 38.5f * i, LENGTH + 10, 18)) {
                    int index = i;
                    gui.capture((x, y) -> move(index, x), mx, my);
                    break;
                }
            }
        }
    }

    private static int value(int index) {
        return Math.round(switch (index) {
            case 0 -> Config.menu;
            case 1 -> Config.hud;
            case 2 -> Config.blur;
            case 3 -> Config.glow;
            case 4 -> Config.radius;
            case 5 -> Config.scale;
            default -> throw new IndexOutOfBoundsException(index);
        });
    }

    private void move(int index, float x) {
        int next = Math.round(lerp(MIN[index], MAX[index], unit((x - RAIL) / LENGTH)));
        if (index == 5) {
            // Scaling moves the slider itself. Solve for the knob's screen position to avoid
            // oscillation on successive drag events, even when the sheet hits the window edges.
            float target = (x - AXIS) * Math.min(SCALE, sizeLimit) * renderedScale;
            float lo = MIN[index], hi = MAX[index];
            for (int step = 0; step < 12; ++step) {
                float v = (lo + hi) / 2;
                float knob = RAIL - AXIS + LENGTH * (v - MIN[index]) / (MAX[index] - MIN[index]);
                if (knob * Math.min(SCALE * v, sizeLimit * renderedScale) < target) lo = v;
                else hi = v;
            }
            next = Math.round((lo + hi) / 2);
        }
        if (next == value(index)) return;
        switch (index) {
            case 0 -> Config.menu = next;
            case 1 -> Config.hud = next;
            case 2 -> Config.blur = next;
            case 3 -> Config.glow = next;
            case 4 -> Config.radius = next;
            case 5 -> Config.scale = next;
        }
        Config.dirty();
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    /** Keeps hue when the user drags through grey or black. Also used for individual features. */
    static final class Picker {
        private static final int[] RAINBOW = {
                0xffff0000, 0xffffff00, 0xff00ff00, 0xff00ffff, 0xff0000ff, 0xffff00ff, 0xffff0000
        };
        private final IntConsumer apply;
        private final float[] hsv = new float[3];
        private float x, y, w, h, bar;
        private int color;

        Picker(IntConsumer apply) { this.apply = apply; }

        void draw(int argb, float x, float y, float w, float h, float gap) {
            if (argb != color) {
                float oldHue = hsv[0], oldSat = hsv[1];
                Color.RGBtoHSB((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, hsv);
                if (hsv[1] == 0) hsv[0] = oldHue;
                if (hsv[2] == 0) hsv[1] = oldSat;
                color = argb;
            }
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            bar = y + h + gap + 3.5f;
            int hue = Color.HSBtoRGB(hsv[0], 1, 1);
            Draw.gradient(x, y, w, h, radius(5), 0xffffffff, hue, 0xff000000, 0xff000000);
            ring(x + w * hsv[1], y + h * (1 - hsv[2]), color, 4.5f);
            Draw.circle(x + 3.5f, bar, 3.5f, RAINBOW[0]);
            Draw.circle(x + w - 3.5f, bar, 3.5f, RAINBOW[0]);
            float step = (w - 7) / 6;
            for (int i = 0; i < 6; ++i) {
                int a = RAINBOW[i], b = RAINBOW[i + 1];
                Draw.gradient(x + 3.5f + i * step, bar - 3.5f, step + .35f, 7, 0, a, b, b, a);
            }
            ring(x + 3.5f + (w - 7) * hsv[0], bar, hue, 5);
        }

        private static void ring(float x, float y, int color, float r) {
            Draw.circle(x, y, r + .7f, 0x72000000);
            Draw.circle(x, y, r, 0xffffffff);
            Draw.circle(x, y, r - 1.4f, color);
        }

        boolean click(ClickGui gui, float mx, float my) {
            if (inside(mx, my, x - 3, y - 3, w + 6, h + 6)) {
                gui.capture((u, v) -> {
                    hsv[1] = unit((u - x) / w);
                    hsv[2] = 1 - unit((v - y) / h);
                    update();
                }, mx, my);
            } else if (inside(mx, my, x - 3, bar - 7, w + 6, 14)) {
                gui.capture((u, v) -> {
                    hsv[0] = unit((u - x - 3.5f) / (w - 7));
                    update();
                }, mx, my);
            } else return false;
            return true;
        }

        private void update() {
            color = Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]);
            apply.accept(color);
        }
    }
}
