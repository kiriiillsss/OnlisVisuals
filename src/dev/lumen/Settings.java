package dev.lumen;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

final class Settings {
    static final int[] colors = {0x61EBD1, 0x86BDFF, 0xB89BFF, 0xFF92BC, 0xFFB36C, 0xEFF3FF};
    static final Path path = FabricLoader.getInstance().getConfigDir().resolve("lumen.properties");
    static final String[] names = {"status", "position", "keys", "armor", "effects",
        "crosshair", "jumpRing", "trail", "clock", "solid"};
    static final boolean[] on = {true,true,true,false,false, false,true,false,true,false};
    // Positions refer to the free space remaining after subtracting the widget size.
    static final double[] x = new double[5], y = new double[5];
    static int theme, size=1;
    static final String[] scales = {"85%", "100%", "115%", "130%"};
    static { reset(); load(); }
    static void reset() {
        for(int i=0;i<5;i++) { x[i]=i>=3?1:0; y[i]=0; }
        y[1]=1; y[2]=0.5; y[3]=0.5; y[4]=0.15;
    }
    static int accent() { return colors[theme]; }
    static void load() {
        if(!Files.isRegularFile(path)) return;
        try(Reader r=Files.newBufferedReader(path)) {
            Properties p=new Properties(); p.load(r);
            for(int i=0;i<on.length;i++)
                on[i]=Boolean.parseBoolean(p.getProperty(names[i],""+on[i]));
            theme=Math.clamp(Integer.parseInt(p.getProperty("theme","0")),0,colors.length-1);
            size=Math.clamp(Integer.parseInt(p.getProperty("size","1")),0,scales.length-1);
            for(int i=0;i<x.length;i++) {
                x[i]=position(p,"x"+i,x[i]); y[i]=position(p,"y"+i,y[i]);
            }
        } catch(Exception e) { System.err.println("Lumen settings: "+e); }
    }
    static double position(Properties p,String k,double fallback) {
        double n=Double.parseDouble(p.getProperty(k,""+fallback));
        return Double.isFinite(n)?Math.clamp(n,0,1):fallback;
    }
    static void save() {
        Properties p=new Properties();
        for(int i=0;i<on.length;i++) p.setProperty(names[i],""+on[i]);
        for(int i=0;i<x.length;i++) {
            p.setProperty("x"+i,""+x[i]); p.setProperty("y"+i,""+y[i]);
        }
        p.setProperty("theme",""+theme); p.setProperty("size",""+size);
        try {
            Files.createDirectories(path.getParent());
            Path tmp=path.resolveSibling("lumen.properties.tmp");
            try(Writer w=Files.newBufferedWriter(tmp)) { p.store(w,"Lumen Visuals"); }
            Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);
        } catch(IOException e) { System.err.println("Lumen settings: "+e); }
    }
}
