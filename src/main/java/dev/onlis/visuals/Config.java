package dev.onlis.visuals;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.EnumMap;
import java.util.Properties;
import static java.nio.file.StandardCopyOption.*;

public final class Config {
    public static int accent = 0xfff1f3f6;
    public static float menu = 68, hud = 58, blur = 12, glow = 38, radius = 9, scale = 80;
    public static boolean glowing = true;
    static final EnumMap<Feature,Position> positions = new EnumMap<>(Feature.class);
    record Position(float x, float y) {}
    private static Path file;
    private static long changed;

    private Config() {}
    public static void dirty() { changed = System.nanoTime(); }
    static void tick() {
        if (changed != 0 && System.nanoTime() - changed > 350_000_000L) flush();
    }

    private static float read(Properties data, String key, float fallback, float min, float max) {
        try {
            float v = Float.parseFloat(data.getProperty(key, ""));
            return Float.isFinite(v) ? Math.clamp(v,min,max) : fallback;
        } catch (NumberFormatException ignored) { return fallback; }
    }

    private static int rgb(Properties data, String key, int fallback) {
        try {
            return 0xff000000 | Integer.parseUnsignedInt(data.getProperty(key,""),16);
        } catch (NumberFormatException ignored) { return fallback; }
    }

    static void load(Path path) {
        file = path;
        if (!Files.isRegularFile(file)) return;
        Properties p = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            LogUtils.getLogger().warn("Cannot read OnlisVisuals settings", e);
            return;
        }
        accent = rgb(p, "accent", accent);
        menu = read(p,"menu",menu,5,100);
        hud = read(p,"hud",hud,5,100);
        blur = read(p,"blur",blur,0,24);
        glow = read(p,"glow",glow,0,100);
        radius = read(p,"radius",radius,0,18);
        scale = read(p,"scale",scale,50,120);
        glowing = Boolean.parseBoolean(p.getProperty("glowing","true"));
        positions.clear();
        for (Feature f : Feature.ALL) {
            String prefix = f.name() + ".";
            f.enabled = Boolean.parseBoolean(p.getProperty(prefix+"enabled", Boolean.toString(f.enabled)));
            int key = (int)read(p,prefix+"bind",f.bind,-1,1007);
            f.bind = key >= 1000 || (key >= 32 && key <= 348 && key != 344 && key != 256) ? key : -1;
            for (Option o : f.options) {
                String name = prefix+o.key;
                if (o.kind == Option.Kind.COLOR) o.setColor(rgb(p, name, o.argb));
                else o.set(read(p,name,o.value,o.min,o.max));
            }
            if (p.containsKey(prefix+"posX") && p.containsKey(prefix+"posY")) {
                positions.put(f, new Position(read(p,prefix+"posX",0,0,1),read(p,prefix+"posY",0,0,1)));
            }
        }
        changed = 0;
    }

    static void flush() {
        if (changed == 0 || file == null) return;
        Properties p = new Properties();
        p.setProperty("accent",Integer.toHexString(accent));
        p.setProperty("menu",Float.toString(menu));
        p.setProperty("hud",Float.toString(hud));
        p.setProperty("blur",Float.toString(blur));
        p.setProperty("glow",Float.toString(glow));
        p.setProperty("radius",Float.toString(radius));
        p.setProperty("scale",Float.toString(scale));
        p.setProperty("glowing",Boolean.toString(glowing));
        for (Feature f : Feature.ALL) {
            String prefix = f.name() + ".";
            p.setProperty(prefix+"enabled",Boolean.toString(f.enabled));
            p.setProperty(prefix+"bind",Integer.toString(f.bind));
            for (Option o : f.options) p.setProperty(prefix+o.key,
                    o.kind == Option.Kind.COLOR ? Integer.toHexString(o.argb) : Float.toString(o.value));
            Position pos = positions.get(f);
            if (pos != null) {
                p.setProperty(prefix+"posX",Float.toString(pos.x));
                p.setProperty(prefix+"posY",Float.toString(pos.y));
            }
        }
        Path tmp = file.resolveSibling(file.getFileName()+".tmp");
        try {
            Files.createDirectories(file.getParent());
            try (var writer = Files.newBufferedWriter(tmp,StandardCharsets.UTF_8)) { p.store(writer,"OnlisVisuals"); }
            try { Files.move(tmp,file,REPLACE_EXISTING,ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp,file,REPLACE_EXISTING); }
            changed = 0;
        } catch (IOException e) {
            changed = System.nanoTime() + 10_000_000_000L;
            LogUtils.getLogger().warn("Cannot save OnlisVisuals settings",e);
        }
    }
}
