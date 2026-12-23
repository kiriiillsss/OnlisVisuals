package dev.onlis.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.lwjgl.glfw.GLFW.*;

/** Screen owns input. GameRenderer draws the menu after the world and HUD. */
final class ClickGui extends Screen {
    private static final String[] TITLES = {"HUD", "PvP", "Animations", "Мир", "Effects", "More"};
    private static final String[] ICONS = {"hud", "pvp", "animations", "world", "effects", "more"};
    private static final float WIDTH = 201, TOP = 218, HEIGHT = 418;
    private static final float LIST_TOP = 261.85f, LIST_HEIGHT = 367, ROW = 30.3f;
    private static final float INNER = 190, PAD = 16, TRACK = 159, RESET = 28;
    static final int TEXT = 0xfff1f3f6, MUTED = 0xffcdd2db;

    private final Column[] columns = new Column[TITLES.length];
    private final View menu = new View(), editor = new View();
    private final Tween visibility = new Tween(0), appearance = new Tween(0);
    private final Tween searchZoom = new Tween(0), searchHover = new Tween(0);
    private final Input search = new Input(false, this::filter);
    private final ThemeEditor theme = new ThemeEditor(this);
    private boolean closing, editing, filtering, shiftHeld, escapeHeld;
    private float zoom = 1;
    private Feature binding;
    private Setting dropdown;
    private Input focused;
    private Drag drag;

    ClickGui() {
        super(Component.literal("OnlisVisuals"));
        for (int i = 0; i < columns.length; ++i) columns[i] = new Column(i);
        for (Feature feature : Feature.ALL) {
            Column column = columns[feature.category];
            column.rows.add(new Row(column, feature));
        }
        visibility.to(1, 200);
    }

    static void open() {
        Minecraft client = Minecraft.getInstance();
        if (client.screen instanceof ClickGui gui) gui.closing = false;
        else client.setScreen(new ClickGui());
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    @Override public void renderBackground(GuiGraphics graphics, int x, int y, float tick) {
        // Only the panels sample the blurred world. Leave the rest of the world untouched.
    }

    @Override public void onClose() {
        closing = true;
        visibility.to(0, 160);
        drag = null;
        binding = null;
        focused = null;
    }

    @Override public void tick() {
        // An overlay can suspend the render hook midway through the closing animation.
        if (closing && minecraft.screen == this && visibility.get() <= 0) super.onClose();
    }

    /** One transform for drawing, hit testing and pointer capture, including animation. */
    static final class View {
        float left, top, scale = 1;

        void set(float cx, float cy, float originX, float originY, float scale) {
            this.scale = scale;
            left = cx - originX * scale;
            top = cy - originY * scale;
        }

        float x(float px) { return (px - left) / scale; }
        float y(float py) { return (py - top) / scale; }
        void push(float opacity) { Draw.push(left, top, scale, opacity); }
    }

    void draw(float mouseX, float mouseY) {
        float shown = visibility.to(closing ? 0 : 1, closing ? 160 : 200);
        if (closing && shown <= 0) {
            if (minecraft.screen == this) super.onClose();
            return;
        }
        float mix = appearance.ease(editing ? 1 : 0, 220);
        float scale = Math.min(1920f / 1353, Math.min(Draw.width() / 1284, Draw.height() / 564));
        menu.set(Draw.width() / 2, Draw.height() / 2, 657, 427,
                scale * (.956f + .044f * shown) * (1 - .025f * mix));
        theme.layout(editor, mix, shown);
        if (mix < 1) {
            menu.push(shown * (1 - mix));
            float mx = editing ? -1000 : menu.x(mouseX);
            float my = editing ? -1000 : menu.y(mouseY);
            drawSearch(mx, my);
            for (Column column : columns) column.draw(mx, my);
            Draw.pop();
        }
        if (mix > 0) {
            editor.push(shown * mix);
            theme.draw(editor.x(mouseX), editor.y(mouseY));
            Draw.pop();
        }
        theme.swatches(menu, editor, mix, shown, mouseX, mouseY);
    }

    private void drawSearch(float mx, float my) {
        float focus = searchZoom.to(focused == search ? 1 : 0, 80);
        float hover = searchHover.to(inside(mx, my, 520, 164, 274, 35) ? 1 : 0, 100);
        zoom = 1 + .026f * focus;
        Draw.push(657 * (1 - zoom), 181.5f * (1 - zoom), zoom, 1);
        Draw.panel(520, 164, 274, 35, radius(10), panelColor());
        Draw.icon("search", 532, 174.5f, 14, Draw.mix(MUTED, Draw.accent(), Math.max(focus, hover)));
        search.draw(555, 181.5f, 226, 12, "Поиск функций");
        Draw.pop();
    }

    private void filter(String query) {
        dropdown = null;
        query = query.strip();
        boolean active = !query.isEmpty();
        if (!active && !filtering) return;
        for (Column column : columns) {
            if (!filtering && active) column.saved = column.target;
            column.target = active ? 0 : column.saved;
            for (Row row : column.rows) {
                row.matches = !active || row.feature.matches(query);
                row.visible.to(row.matches ? 1 : 0, 150);
            }
        }
        filtering = active;
    }

    void editTheme(boolean open) {
        drag = null;
        dropdown = null;
        focused = null;
        editing = open;
        appearance.ease(open ? 1 : 0, 220);
    }

    void capture(Drag action, float x, float y) {
        drag = action;
        drag.move(x, y);
    }

    interface Drag { void move(float x, float y); }

    private void bind(int key) {
        binding.bind = key;
        binding = null;
        Config.dirty();
    }

    private float px(double x) { return (float)(x * Draw.width() / Math.max(1, width)); }
    private float py(double y) { return (float)(y * Draw.height() / Math.max(1, height)); }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (closing) return true;
        int button = event.button();
        if (binding != null) {
            bind(1000 + button);
            return true;
        }
        float x = px(event.x()), y = py(event.y());
        drag = null;
        Input previous = focused;
        focused = null;
        if (theme.clickSwatch(x, y, button)) {
            dropdown = null;
            return true;
        }
        if (editing) {
            theme.click(editor.x(x), editor.y(y), button, previous, twice);
            return true;
        }
        float mx = menu.x(x), my = menu.y(y);
        float sx = 657 + (mx - 657) / zoom, sy = 181.5f + (my - 181.5f) / zoom;
        Setting prior = dropdown;
        dropdown = null;
        if (inside(sx, sy, 520, 164, 274, 35)) {
            if (button == GLFW_MOUSE_BUTTON_LEFT) {
                search.click(sx, twice);
                if (!twice) drag = (u, v) -> search.selectTo(657 + (u - 657) / zoom);
            }
            return true;
        }
        for (Column column : columns) {
            if (inside(mx, my, column.x, LIST_TOP, WIDTH, LIST_HEIGHT)) {
                column.click(mx, my, button, prior);
                break;
            }
        }
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag != null && event.button() == GLFW_MOUSE_BUTTON_LEFT) {
            View view = editing ? editor : menu;
            drag.move(view.x(px(event.x())), view.y(py(event.y())));
        }
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == GLFW_MOUSE_BUTTON_LEFT) drag = null;
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (editing || closing || drag != null || binding != null) return true;
        float mx = menu.x(px(x)), my = menu.y(py(y));
        for (Column column : columns) {
            if (inside(mx, my, column.x, TOP, WIDTH, HEIGHT)) {
                column.scroll((float)(dy == 0 ? dx : dy));
                break;
            }
        }
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW_KEY_RIGHT_SHIFT) {
            if (!shiftHeld) {
                if (closing) {
                    closing = false;
                    visibility.to(1, 200);
                }
                else onClose();
            }
            shiftHeld = true;
        } else if (key == GLFW_KEY_ESCAPE) {
            if (!escapeHeld && !closing) {
                if (binding != null) binding = null;
                else if (editing) editTheme(false);
                else onClose();
            }
            escapeHeld = true;
        } else if (!closing) {
            if (binding != null && key != GLFW_KEY_UNKNOWN) bind(key == GLFW_KEY_DELETE ? -1 : key);
            else if (focused != null) focused.key(key, event.modifiers());
        }
        return true;
    }

    @Override public boolean keyReleased(KeyEvent event) {
        if (event.key() == GLFW_KEY_RIGHT_SHIFT) shiftHeld = false;
        if (event.key() == GLFW_KEY_ESCAPE) escapeHeld = false;
        return true;
    }

    @Override public boolean charTyped(CharacterEvent event) {
        if (focused != null && binding == null && !closing && event.isAllowedChatCharacter()) {
            focused.insert(event.codepointAsString());
        }
        return true;
    }

    private final class Column {
        final List<Row> rows = new ArrayList<>();
        final Tween offset = new Tween(0);
        final int index;
        final float x;
        float target, saved;

        Column(int index) {
            this.index = index;
            x = 29 + 211 * index;
        }

        float limit() {
            float total = 0;
            for (Row row : rows) total += row.fullHeight();
            return Math.max(0, total - LIST_HEIGHT);
        }

        void scroll(float amount) {
            target = Math.clamp(target - amount * ROW * 1.8f, 0, limit());
            offset.to(target, 180);
        }

        // Work in the final layout, so a moving accordion never restarts the scroll tween.
        void reveal(Row row, Setting field) {
            float start = 0;
            for (Row other : rows) {
                if (other == row) break;
                start += other.fullHeight();
            }
            float end = start + row.fullHeight();
            if (field != null) {
                start += ROW + 3;
                for (Setting item : row.settings) {
                    if (item == field) break;
                    start += item.fullHeight();
                }
                end = start + field.fullHeight() + 3;
            }
            target = Math.clamp(target, Math.max(0, Math.min(start, end - LIST_HEIGHT)), start);
        }

        void draw(float mx, float my) {
            Draw.panel(x, TOP, WIDTH, HEIGHT, radius(10), panelColor());
            Draw.icon(ICONS[index], x + 13, TOP + 12, 15, TEXT);
            Draw.bold(TITLES[index], x + 37, TOP + 20, 13, TEXT);
            Draw.round(x + 11, TOP + 39, 179, .8f, .4f, 0x27ffffff);
            float height = 0;
            for (Row row : rows) {
                row.layout();
                height += row.height;
            }
            target = Math.min(target, limit());
            float scroll = Math.min(offset.to(target, 180), Math.max(0, height - LIST_HEIGHT));
            float y = LIST_TOP - scroll;
            boolean overflow = height > LIST_HEIGHT;
            if (overflow) Draw.clip(x, LIST_TOP, WIDTH, LIST_HEIGHT);
            boolean hovered = inside(mx, my, x, LIST_TOP, WIDTH, LIST_HEIGHT);
            for (Row row : rows) {
                row.y = y;
                if (row.height > .01f && y < LIST_TOP + LIST_HEIGHT && y + row.height > LIST_TOP) {
                    row.draw(mx, hovered ? my : -1000);
                }
                y += row.height;
            }
            if (overflow) Draw.unclip();
        }

        void click(float mx, float my, int button, Setting prior) {
            for (Row row : rows) {
                if (!row.matches || my < row.y || my >= row.y + row.height) continue;
                if (my < row.y + ROW) {
                    row.press.snap(1);
                    switch (button) {
                        case GLFW_MOUSE_BUTTON_LEFT -> row.feature.toggle();
                        case GLFW_MOUSE_BUTTON_RIGHT -> {
                            row.expanded = !row.expanded;
                            row.reveal.ease(row.expanded ? 1 : 0, row.expanded ? 240 : 200);
                            if (row.expanded) reveal(row, null);
                        }
                        case GLFW_MOUSE_BUTTON_MIDDLE -> binding = row.feature;
                    }
                } else if (row.expanded && button == GLFW_MOUSE_BUTTON_LEFT) {
                    row.click(mx, my, prior);
                }
                return;
            }
        }
    }

    private final class Row {
        final Column column;
        final Feature feature;
        final Setting[] settings;
        final Tween reveal, active, hover = new Tween(0), press = new Tween(0);
        final Tween visible = new Tween(1), resetHover = new Tween(0), resetPress = new Tween(0);
        boolean matches = true, expanded;
        float y, height, content, alpha, amount;
        int lastBind = Integer.MIN_VALUE;
        String bindName = "";

        Row(Column column, Feature feature) {
            this.column = column;
            this.feature = feature;
            settings = new Setting[feature.options.size()];
            for (int i = 0; i < settings.length; ++i) settings[i] = new Setting(this, feature.options.get(i));
            expanded = feature == Feature.AMBIENT;
            reveal = new Tween(expanded ? 1 : 0);
            active = new Tween(feature.enabled ? 1 : 0);
        }

        float fullHeight() {
            if (!matches) return 0;
            if (!expanded) return ROW;
            float h = ROW + RESET + 6;
            for (Setting setting : settings) h += setting.fullHeight();
            return h;
        }

        void layout() {
            amount = reveal.get();
            content = RESET;
            if (amount > 0) for (Setting setting : settings) content += setting.layout();
            // Use one sample throughout the frame, including both ends of each clip/push pair.
            alpha = visible.get();
            height = alpha * (ROW + (content + 6) * amount);
        }

        void draw(float mx, float my) {
            float x = column.x, cy = y + ROW / 2;
            if (alpha < 1) {
                Draw.clip(x, y, WIDTH, height);
                Draw.push(0, 0, 1, alpha);
            }
            float over = hover.to(my >= y && my < y + ROW ? 1 : 0, 100);
            float down = press.to(0, 80);
            float on = active.ease(feature.enabled ? 1 : 0, 150);
            float highlight = Math.max(amount, Math.max(.58f * over, down));
            if (highlight > 0) Draw.round(x + 5, y + 1.5f, INNER, ROW - 3, radius(6),
                    Draw.alpha(Draw.mix(0xff36393f, 0xff484c53, down), highlight));
            if (lastBind != feature.bind) {
                lastBind = feature.bind;
                bindName = feature.keyName();
            }
            float right = x + 157;
            if (binding == feature || feature.bind >= 0) {
                String key = binding == feature ? "…" : bindName;
                float textWidth = Draw.measure(key, 9.5f), w = Math.max(17, textWidth + 7);
                Draw.round(x + 152 - w, cy - 8, w, 16, radius(4),
                        binding == feature ? Draw.alpha(Draw.accent(), .32f) : 0x27ffffff);
                Draw.text(key, x + 152 - (w + textWidth) / 2, cy, 9.5f, TEXT);
                right = x + 146 - w;
            }
            float size = Math.min(11.6f, (right - x - 11) * 11.6f / Draw.measure(feature.title, 11.6f));
            Draw.text(feature.title, x + 11, cy, size, Draw.mix(MUTED, TEXT, Math.max(on, over)));
            toggle(x + 163, cy, 27, on, down);
            if (amount > 0 && height > ROW + 3) drawSettings(mx, my);
            if (alpha < 1) {
                Draw.pop();
                Draw.unclip();
            }
        }

        void drawSettings(float mx, float my) {
            float x = column.x + 5, top = y + ROW + 3, h = Math.min(content, height - ROW - 3);
            Draw.clip(x, top, INNER, h);
            Draw.push(0, 0, 1, amount);
            Draw.round(x, top, INNER, h, radius(7), Draw.alpha(0xff2a2d32, Config.menu / 68));
            float pos = top;
            if (my < top || my >= top + h) my = -1000;
            for (Setting setting : settings) {
                setting.draw(x, pos, mx, my);
                pos += setting.height;
            }
            float r = resetHover.to(inside(mx, my, x, pos, INNER, RESET) ? 1 : 0, 100);
            float p = resetPress.to(0, 80);
            int color = Draw.mix(MUTED, Draw.accent(), Math.max(r, p));
            float size = 10.5f - .5f * p;
            float left = x + (INNER - Draw.measure("Сброс", size) - 16) / 2;
            Draw.icon("reset", left, pos + 8, 11.5f, color);
            Draw.text("Сброс", left + 16, pos + 14, size, color);
            Draw.pop();
            Draw.unclip();
        }

        void click(float mx, float my, Setting prior) {
            float inner = column.x + 5, top = y + ROW + 3;
            if (!inside(mx, my, inner, top, INNER, content)) return;
            for (Setting setting : settings) {
                if (my < top + setting.height) {
                    setting.click(inner, top, mx, my, prior);
                    return;
                }
                top += setting.height;
            }
            resetPress.snap(1);
            feature.reset();
        }
    }

    private final class Setting {
        final Row row;
        final Option option;
        final boolean segmented;
        final float base, extra;
        final Tween open = new Tween(0), hover = new Tween(0), press = new Tween(0), selected;
        final ThemeEditor.Picker picker;
        float height, cachedValue = Float.NaN;
        int cachedColor;
        String display;

        Setting(Row row, Option option) {
            this.row = row;
            this.option = option;
            segmented = row.feature == Feature.AMBIENT && option.kind == Option.Kind.MODE;
            base = switch (option.kind) {
                case NUMBER -> 37;
                case MODE -> segmented ? 58 : 31;
                default -> 28;
            };
            extra = switch (option.kind) {
                case COLOR -> 111;
                case MODE -> segmented ? 0 : 21 * option.choices.length + 4;
                default -> 0;
            };
            height = base;
            selected = new Tween(option.value);
            picker = option.kind == Option.Kind.COLOR ? new ThemeEditor.Picker(option::setColor) : null;
        }

        float fullHeight() { return base + (dropdown == this ? extra : 0); }

        float layout() {
            boolean showing = dropdown == this;
            height = base + extra * open.ease(showing ? 1 : 0, showing ? 240 : 200);
            return height;
        }

        void draw(float x, float y, float mx, float my) {
            if (cachedValue != option.value || cachedColor != option.argb) {
                display = option.display();
                cachedValue = option.value;
                cachedColor = option.argb;
            }
            float over = hover.to(inside(mx, my, x, y, INNER, base) ? 1 : 0, 100);
            float down = press.to(0, 80);
            int text = Draw.mix(MUTED, TEXT, Math.max(over, down));
            float left = x + PAD, right = left + TRACK, mid = y + base / 2;
            switch (option.kind) {
                case NUMBER -> {
                    Draw.text(option.label, left, y + 11, 10.4f, TEXT);
                    rightText(display, right, y + 11, 10, MUTED);
                    slider(left, y + 26.5f, TRACK, (option.value - option.min) / (option.max - option.min), over);
                }
                case BOOL -> {
                    Draw.text(option.label, left, mid, 10.4f, text);
                    toggle(right - 23, mid, 23, selected.ease(option.value, 150), down);
                }
                case COLOR -> {
                    Draw.text(option.label, left, mid, 10.4f, text);
                    rightText(display, right - 22, mid, 10, TEXT);
                    Draw.round(right - 15, mid - 6, 15, 12, radius(3), option.argb);
                }
                case MODE -> {
                    if (segmented) {
                        Draw.text(option.label, left, y + 13, 10.4f, TEXT);
                        float w = (INNER - 20) / option.choices.length;
                        Draw.round(x + 10, y + 24, INNER - 20, 23, radius(5), 0xff1d2025);
                        Draw.round(x + 12 + w * selected.to(option.value, 150), y + 26, w - 4, 19, radius(4), 0xff45494e);
                        for (int i = 0; i < option.choices.length; ++i) {
                            String name = option.choices[i];
                            float cx = x + 10 + (i + .5f) * w;
                            boolean hot = inside(mx, my, cx - w / 2, y + 24, w, 23);
                            Draw.text(name, cx - Draw.measure(name, 9.1f) / 2, y + 35.5f, 9.1f,
                                    i == option.value || hot ? TEXT : MUTED);
                        }
                    } else {
                        Draw.text(option.label, left, mid, 10.4f, text);
                        Draw.round(right - 94, mid - 10, 94, 20, radius(4), Draw.mix(0xff1d2025, 0xff373a41, over));
                        Draw.text(display, right - 88, mid, 9.6f, TEXT);
                        Draw.icon("chevron", right - 15, mid - 5, 10, MUTED);
                    }
                }
            }
            if (height <= base) return;
            Draw.clip(x, y + base, INNER, height - base);
            Draw.push(0, 0, 1, open.get());
            if (picker != null) {
                picker.draw(option.argb, left, y + base + 2, TRACK, 80, 10);
            } else {
                Draw.round(left, y + base, TRACK, extra - 4, radius(4), 0xff1d2025);
                for (int i = 0; i < option.choices.length; ++i) {
                    float top = y + base + 21 * i;
                    boolean hot = inside(mx, my, left, top, TRACK, 21);
                    if (i == option.value || hot) Draw.round(left + 1, top + 1, TRACK - 2, 19, radius(4),
                            i == option.value ? 0xff45494e : 0xff34373e);
                    Draw.text(option.choices[i], left + 7, top + 10.5f, 10, TEXT);
                }
            }
            Draw.pop();
            Draw.unclip();
        }

        void click(float x, float y, float mx, float my, Setting prior) {
            float left = x + PAD;
            press.snap(1);
            if (my >= y + base) {
                if (this != prior) return;
                if (picker != null) {
                    dropdown = this;
                    picker.click(ClickGui.this, mx, my);
                } else if (inside(mx, my, left, y + base, TRACK, extra - 4)) {
                    option.set((int)((my - y - base) / 21));
                }
                return;
            }
            if (segmented) {
                if (inside(mx, my, x + 10, y + 24, INNER - 20, 23)) {
                    option.set((int)((mx - x - 10) * option.choices.length / (INNER - 20)));
                }
            } else if (extra > 0) {
                if (prior != this) {
                    dropdown = this;
                    row.column.reveal(row, this);
                }
            } else if (option.kind == Option.Kind.BOOL) {
                option.set(1 - option.value);
            } else if (my >= y + 17) {
                capture((u, v) -> option.set(option.min + (option.max - option.min) * unit((u - left) / TRACK)), mx, my);
            }
        }
    }

    static void slider(float x, float y, float w, float amount, float hover) {
        float filled = w * unit(amount), knob = 3.65f + hover * .55f;
        int color = Draw.accent();
        Draw.round(x, y - 1.25f, w, 2.5f, 1.25f, 0xff555a62);
        if (Config.glowing && Config.glow > 0) {
            Draw.glow(x, y - 1, filled, 2, 1, 5, Draw.alpha(color, Config.glow * .009f));
            Draw.glow(x + filled - 3, y - 3, 6, 6, 3, 6, Draw.alpha(color, Config.glow * .01f));
        }
        Draw.round(x, y - 1.25f, filled, 2.5f, 1.25f, color);
        Draw.circle(x + filled, y, knob, color);
    }

    static void toggle(float x, float cy, float w, float amount, float down) {
        float r = w * 7 / 27;
        if (Config.glowing && Config.glow > 0 && amount > 0) {
            Draw.glow(x, cy - r, w, 2 * r, r, 7, Draw.alpha(Draw.accent(), amount * Config.glow * .006f));
        }
        Draw.round(x, cy - r, w, 2 * r, r, Draw.mix(0xff484d55, Draw.accent(), amount));
        Draw.circle(x + r + (w - 2 * r) * amount, cy, r * (.714f - .07f * down),
                Draw.mix(0xffcfd4dc, 0xff2b2f35, amount));
    }

    static float radius(float r) { return r * Config.radius / 9; }
    static float unit(float value) { return Math.clamp(value, 0, 1); }
    static int panelColor() {
        float transmission = 1 - Config.menu * .01f;
        return Draw.alpha(0xff171a1e, 1 - transmission * transmission);
    }
    static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    static void rightText(String value, float x, float y, float size, int color) {
        Draw.text(value, x - Draw.measure(value, size), y, size, color);
    }

    /** Single-line editor shared by search and HEX. The caret and selection stay inside the scissor. */
    final class Input {
        private final boolean hex;
        private final Consumer<String> change;
        private String text = "";
        private int caret, anchor;
        private float start, fontSize, offset;
        private double blink;

        Input(boolean hex, Consumer<String> change) {
            this.hex = hex;
            this.change = change;
        }

        void sync(String value) {
            if (focused != this && !text.equals(value)) {
                text = value;
                anchor = caret = value.length();
                offset = 0;
            }
        }

        void draw(float x, float y, float width, float size, String placeholder) {
            fontSize = size;
            boolean active = focused == this;
            float pos = advance(caret);
            if (active) offset = Math.clamp(offset, Math.max(0, pos - width + 2), pos);
            else offset = 0;
            start = x - offset;
            Draw.clip(x - 1, y - size, width + 2, size * 2);
            if (active && anchor != caret) {
                float a = advance(anchor);
                Draw.round(start + Math.min(a, pos), y - size * .65f, Math.abs(pos - a), size * 1.3f, 1,
                        Draw.alpha(Draw.accent(), .25f));
            }
            if (text.isEmpty() && !active) Draw.text(placeholder, x, y, size, MUTED);
            else Draw.text(text, start, y, size, TEXT);
            if (active && (Draw.time() - blink) % 1 < .58) {
                Draw.round(start + pos, y - .56f * size, .95f, size * 1.12f, .45f, Draw.accent());
            }
            Draw.unclip();
        }

        private float advance(int index) {
            return index == 0 ? 0 : Draw.measure(text.substring(0, index), fontSize);
        }

        void click(float x, boolean all) {
            focused = this;
            selectTo(x);
            anchor = caret;
            if (all) {
                anchor = 0;
                caret = text.length();
            }
        }

        void selectTo(float x) {
            int i = 0;
            while (i < text.length() && x - start > (advance(i) + advance(i + 1)) / 2) ++i;
            caret = i;
            blink = Draw.time();
        }

        void insert(String raw) {
            int left = Math.min(anchor, caret), right = Math.max(anchor, caret);
            int room = (hex ? 6 : 64) - text.length() + right - left;
            StringBuilder buffer = new StringBuilder();
            for (int i = 0; i < raw.length() && buffer.length() < room; ++i) {
                char ch = raw.charAt(i);
                if (hex) {
                    if (Character.digit(ch, 16) >= 0 && ch < 128) buffer.append(Character.toUpperCase(ch));
                } else if (!Character.isISOControl(ch) && !Character.isSurrogate(ch)) {
                    buffer.append(ch);
                }
            }
            if (buffer.isEmpty() && !raw.isEmpty()) return;
            text = text.substring(0, left) + buffer + text.substring(right);
            caret = anchor = left + buffer.length();
            blink = Draw.time();
            change.accept(text);
        }

        void key(int key, int modifiers) {
            boolean ctrl = (modifiers & (GLFW_MOD_CONTROL | GLFW_MOD_SUPER)) != 0;
            boolean shift = (modifiers & GLFW_MOD_SHIFT) != 0;
            int left = Math.min(anchor, caret), right = Math.max(anchor, caret);
            blink = Draw.time();
            if (ctrl && key == GLFW_KEY_A) {
                anchor = 0;
                caret = text.length();
            } else if (ctrl && (key == GLFW_KEY_C || key == GLFW_KEY_X)) {
                if (left != right) {
                    minecraft.keyboardHandler.setClipboard(text.substring(left, right));
                    if (key == GLFW_KEY_X) insert("");
                }
            } else if (ctrl && key == GLFW_KEY_V) {
                insert(minecraft.keyboardHandler.getClipboard());
            } else if (key == GLFW_KEY_BACKSPACE || key == GLFW_KEY_DELETE) {
                if (caret == anchor) {
                    if (key == GLFW_KEY_BACKSPACE) anchor = ctrl ? 0 : Math.max(0, caret - 1);
                    else anchor = ctrl ? text.length() : Math.min(text.length(), caret + 1);
                }
                insert("");
            } else if (key == GLFW_KEY_ENTER || key == GLFW_KEY_KP_ENTER) {
                focused = null;
            } else {
                switch (key) {
                    case GLFW_KEY_LEFT -> caret = ctrl ? 0 : !shift && left < right ? left : Math.max(0, caret - 1);
                    case GLFW_KEY_RIGHT -> caret = ctrl ? text.length() : !shift && left < right ? right : Math.min(text.length(), caret + 1);
                    case GLFW_KEY_HOME -> caret = 0;
                    case GLFW_KEY_END -> caret = text.length();
                    default -> { return; }
                }
                if (!shift) anchor = caret;
            }
        }
    }
}
